package com.msoft.mbi.data.services.impl;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.*;
import com.msoft.mbi.data.api.data.inputs.AnalysisInput;
import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.indicator.Expression;
import com.msoft.mbi.data.api.data.indicator.Field;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.api.dtos.indicators.FieldDTO;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.api.mapper.indicators.IndicatorMapper;
import com.msoft.mbi.data.api.mapper.indicators.entities.BIAnalysisFieldToFieldDTOMapper;
import com.msoft.mbi.data.api.mapper.indicators.entities.BIIndToIndicatorDTOMapper;
import com.msoft.mbi.data.services.*;
import com.msoft.mbi.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Log4j2
@Service
@RequiredArgsConstructor
public class AnalysisServiceImpl implements AnalysisService {

    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final BIAreaService areaService;
    private final BIUserIndService userIndService;
    private final BIUserGroupIndService userGroupIndService;
    private final BIIndService indService;
    private final AnalysisFieldIdentifiers fieldIdentifiers;
    private final com.msoft.mbi.data.services.IndicatorRevision revisions;
    private final ObjectMapper objectMapper;

    private final com.msoft.mbi.data.query.ReportExecutor reportExecutor;
    private final BITenantService tenantService;
    private final BICompanyService companyService;
    private final BIUserService userService;
    private final BIIndToIndicatorDTOMapper biIndToIndicatorDTOMapper;
    private final IndicatorMapper indicatorMapper;
    private final BIAnalysisFieldToFieldDTOMapper biAnalysisFieldToFieldDTOMapper;

    // Cache the fully computed table per analysis so pages don't re-execute the report.
    private static final long TABLE_CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final int TABLE_CACHE_MAX_ENTRIES = 32;
    private final Map<Integer, CachedTable> tableCache = new ConcurrentHashMap<>();

    private record CachedTable(long timestamp, long editSequence, ObjectNode table) {}

    @Override
    @org.springframework.transaction.annotation.Transactional
    public IndicatorDTO createAnalysis(AnalysisInput analysisInput, String tenantId) {
        access.requireAdmin();
        validateInput(analysisInput);
        if (analysisInput.getId() != null) throw new IllegalArgumentException("New analyses must not specify an id");
        if (analysisInput.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        access.requireConnection(UUID.fromString(tenantId));
        areaService.findById(analysisInput.getBiAreaByArea().getId());
        if (analysisInput.getPermissions() == null) analysisInput.setPermissions(List.of());
        for (AnalysisPermission permission : analysisInput.getPermissions()) {
            if (permission.getType() == PermissionType.USER) access.requireUser(permission.getUserId());
            else if (permission.getType() == PermissionType.GROUP) access.requireGroup(permission.getGroupId());
            else throw new IllegalArgumentException("Invalid permission type");
        }

        BIIndEntity biIndEntity = this.buildBIInd(analysisInput);

        List<BIAnalysisFieldEntity> fields = this.buildEntityFieldsFromFieldDto(analysisInput.getFields());

        fieldIdentifiers.assignForNewIndicator(fields);
        fields.forEach(biIndEntity::addField);

        BIIndEntity savedEntity = this.indService.save(biIndEntity);

        analysisInput.setId(savedEntity.getId());

        this.savePermissions(savedEntity, analysisInput);

        return this.biIndToIndicatorDTOMapper.biEntityToDTO(savedEntity);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public IndicatorDTO updateAnalysis(AnalysisInput analysisInput, int id) {
        BIIndEntity biIndEntity = access.requireIndicator(id, true);
        validateInput(analysisInput);
        com.msoft.mbi.data.security.Versions.requireCurrent(analysisInput.getVersion(), biIndEntity.getVersion());
        revisions.touch(id);
        tableCache.remove(id);

        int currentUserId = this.userService.getCurrentUserId();
        biIndEntity.setLastUpdatedUser(currentUserId);

        biIndEntity.setTableType(analysisInput.getTableType());
        biIndEntity.setPaginate(analysisInput.isPaginate());

        if (analysisInput.getFields() != null && !analysisInput.getFields().isEmpty()) {
            List<BIAnalysisFieldEntity> fields = buildEntityFieldsFromFieldDto(analysisInput.getFields());
            fields.forEach(biIndEntity::updateField);
        }

        if (analysisInput.getBiAreaByArea() != null && analysisInput.getBiAreaByArea().getId() != null) {
            biIndEntity.setBiAreaByArea(areaService.findById(analysisInput.getBiAreaByArea().getId()));
        }

        if (analysisInput.getBiSearchClause() != null && biIndEntity.getBiSearchClause() != null) {
            biIndEntity.getBiSearchClause().setSqlText(analysisInput.getBiSearchClause().getSqlText());
        }
        if (analysisInput.getBiFromClause() != null && biIndEntity.getBiFromClause() != null) {
            biIndEntity.getBiFromClause().setSqlText(analysisInput.getBiFromClause().getSqlText());
        }
        if (analysisInput.getBiWhereClause() != null && biIndEntity.getBiWhereClause() != null) {
            biIndEntity.getBiWhereClause().setSqlText(analysisInput.getBiWhereClause().getSqlText());
        }

        // Replace permission grants when provided.
        if (analysisInput.getPermissions() != null) {
            for (AnalysisPermission permission : analysisInput.getPermissions()) {
                if (permission.getType() == PermissionType.USER) access.requireUser(permission.getUserId());
                else if (permission.getType() == PermissionType.GROUP) access.requireGroup(permission.getGroupId());
            }
            analysisInput.setId(id);
            this.userIndService.deleteByIndicatorId(id);
            this.userGroupIndService.deleteByIndicatorId(id);
            this.userIndService.saveAll(buildUserPermissions(analysisInput));
            this.userGroupIndService.saveAll(buildUserGroupPermissions(analysisInput));
        }

        this.indService.update(id, biIndEntity);

        return this.biIndToIndicatorDTOMapper.biEntityToDTO(biIndEntity);
    }

    @Override
    public ObjectNode getTableAsJson(IndicatorDTO dto) {
        return getTableAsJson(dto, null, null, false);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public IndicatorDTO patchAnalysis(int id, com.msoft.mbi.data.api.data.inputs.AnalysisPatch patch) {
        BIIndEntity entity = access.requireIndicator(id, true);
        if (patch.getPaginate() != null) {
            entity.setPaginate(patch.getPaginate());
        }
        // Deliberately no revisions.touch / tableCache eviction: pagination is
        // applied after the cached table is read, so the report stays valid.
        BIIndEntity saved = this.indService.update(id, entity);
        return this.biIndToIndicatorDTOMapper.biEntityToDTO(saved);
    }

    @Override
    public com.msoft.mbi.data.api.dtos.ExpressionValidationDTO validateExpression(int id, String expression) {
        access.requireIndicator(id, false);
        if (expression == null || expression.isBlank() || expression.length() > 4000) {
            return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(), "The expression is empty or too long");
        }
        if (!isBalanced(expression)) {
            return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(), "Unbalanced parentheses");
        }

        String upper = expression.trim().toUpperCase();
        boolean conditional = upper.startsWith("SE(") || upper.startsWith("IF(");
        if (!conditional && upper.matches(".*(<=|>=|<>|[<>=]).*")) {
            return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(),
                    "Comparisons are only allowed inside a conditional expression, e.g. SE(#$2$! > 10; 1; 0)");
        }
        if (upper.matches(".*\\b(SUM|AVG|MIN|MAX|COUNT)\\(.*")) {
            return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(),
                    "Do not aggregate inside the expression - the field aggregation is applied around it");
        }

        try {
            Indicator ind = indicatorMapper.dtoToIndicator(this.indService.getBIIndLogicDTO(id));

            if (conditional) {
                com.msoft.mbi.data.api.data.filters.ConditionalExpression conditionalExpression =
                        com.msoft.mbi.data.api.data.htmlbuilder.StringHelper.getExpressionConditional(expression, ind);
                com.msoft.mbi.data.api.data.indicator.ExpressionCondition condition = conditionalExpression.getExpConditionalPart();
                List<Expression> parts = java.util.Arrays.asList(
                        condition.getFirstAttribute(), condition.getSecondAttribute(),
                        conditionalExpression.getExpPartTrue(), conditionalExpression.getExpPartFalse());

                List<Field> references = new ArrayList<>();
                for (Expression part : parts) {
                    if (part == null || part.getExpressionParts() == null || part.getExpressionParts().isEmpty()) {
                        return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(),
                                "Every part of SE(condition; value; value) must be a valid expression (string constants are not supported)");
                    }
                    if (!collectExpressionFields(part.getExpressionParts(), references)) {
                        return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(), "The expression references a field that is not part of this analysis");
                    }
                }
                return metricReferences(references);
            }

            Expression parsed = ind.getFieldExpression(expression);
            List<Field> references = new ArrayList<>();
            if (parsed.getExpressionParts() == null || parsed.getExpressionParts().isEmpty()) {
                return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(), "The expression does not contain any value");
            }
            if (!collectExpressionFields(parsed.getExpressionParts(), references)) {
                return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(), "The expression references a field that is not part of this analysis");
            }
            return metricReferences(references);
        } catch (Exception e) {
            return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(),
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static com.msoft.mbi.data.api.dtos.ExpressionValidationDTO metricReferences(List<Field> references) {
        for (Field reference : references) {
            if (!"M".equals(reference.getFieldType())) {
                return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(false, List.of(),
                        "Expressions can only reference metrics: " + reference.getTitle() + " is a dimension");
            }
        }
        return new com.msoft.mbi.data.api.dtos.ExpressionValidationDTO(true, references.stream().map(Field::getTitle).toList(), null);
    }

    private static boolean isBalanced(String expression) {
        int depth = 0;
        for (char ch : expression.toCharArray()) {
            if (ch == '(') depth++;
            else if (ch == ')' && --depth < 0) return false;
        }
        return depth == 0;
    }

    /** Collects referenced fields; false when a reference could not be resolved. */
    private static boolean collectExpressionFields(List<?> parts, List<Field> references) {
        if (parts == null) {
            return true;
        }
        for (Object part : parts) {
            if (part instanceof Expression nested) {
                if (!collectExpressionFields(nested.getExpressionParts(), references)) return false;
            } else if (part instanceof Field field) {
                references.add(field);
            } else if (part == null) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ObjectNode getTableAsJson(IndicatorDTO dto, Integer page, Integer size, boolean refresh) {
        BIIndEntity saved = access.requireIndicator(dto.getCode(), false);
        if (!Objects.equals(saved.getConnectionId(), dto.getTenantId())) access.requireAdmin();
        access.requireConnection(dto.getTenantId());

        com.msoft.mbi.data.query.ReportInputValidator.validate(dto);

        if (refresh) {
            tableCache.remove(dto.getCode());
        }

        ObjectNode fullTable = getCachedTable(dto, saved.getEditSequence());

        ObjectNode resultNode = objectMapper.createObjectNode();
        resultNode.set("indicator", objectMapper.valueToTree(dto));

        // No paging requested: return the full table (unchanged shape).
        if (page == null || size == null) {
            resultNode.set("table", fullTable);
            return resultNode;
        }

        JsonNode rowsNode = fullTable.get("rows");
        List<JsonNode> dataRows = new ArrayList<>();
        List<JsonNode> totalRows = new ArrayList<>();
        if (rowsNode != null && rowsNode.isArray()) {
            for (JsonNode row : rowsNode) {
                (isTotalRow(row) ? totalRows : dataRows).add(row);
            }
        }

        int total = dataRows.size();
        int safeSize = Math.max(1, size);
        int from = Math.max(0, Math.min(page * safeSize, total));
        int to = Math.min(from + safeSize, total);

        ObjectNode pageTable = fullTable.deepCopy();
        ArrayNode pageRows = pageTable.putArray("rows");
        for (int i = from; i < to; i++) {
            pageRows.add(dataRows.get(i));
        }

        ObjectNode meta = resultNode.putObject("meta");
        meta.put("page", page);
        meta.put("size", safeSize);
        meta.put("totalRows", total);
        meta.put("totalPages", (int) Math.ceil(total / (double) safeSize));

        ArrayNode totals = resultNode.putArray("totals");
        totalRows.forEach(totals::add);

        resultNode.set("table", pageTable);
        return resultNode;
    }

    @Override
    public void validateAnalysis(com.msoft.mbi.data.api.dtos.AnalysisValidateDTO dto) {
        if (dto == null) throw new IllegalArgumentException("Validation input required");
        if (dto.fieldCount() < 1 || dto.fieldCount() > 128)
            throw new com.msoft.mbi.cube.limits.ReportLimitException("REPORT_FIELD_LIMIT");
        if ((dto.fromClause() != null && dto.fromClause().length() > 65_536)
                || (dto.whereClause() != null && dto.whereClause().length() > 65_536))
            throw new com.msoft.mbi.cube.limits.ReportLimitException("REPORT_QUERY_LIMIT");
        com.msoft.mbi.data.query.ReportInputValidator.validateJoins(dto.fromClause(), dto.whereClause());
    }

    private ObjectNode getCachedTable(IndicatorDTO dto, long editSequence) {
        int id = dto.getCode();
        long now = System.currentTimeMillis();

        CachedTable cached = tableCache.get(id);
        // editSequence is bumped by IndicatorRevision.touch() on any edit
        // (analysis update, filter save, field changes), so a mismatch means
        // the cached table is stale.
        if (cached != null && cached.editSequence() == editSequence && now - cached.timestamp() < TABLE_CACHE_TTL_MS) {
            return cached.table();
        }

        try {
            BITenantEntity biTenant = tenantService.findById(dto.getTenantId());
            Indicator ind = indicatorMapper.dtoToIndicator(dto);

            ObjectNode table = reportExecutor.execute(ind, biTenant, report -> report.getJsonTable(true));

            if (tableCache.size() >= TABLE_CACHE_MAX_ENTRIES) {
                tableCache.values().removeIf(entry -> now - entry.timestamp() >= TABLE_CACHE_TTL_MS);
            }
            tableCache.put(id, new CachedTable(now, editSequence, table));
            return table;
        } catch (BIException e) {
            log.warn("Could not prepare indicator {}", dto.getCode(), e);
            return objectMapper.createObjectNode().put("error", "Could not process analysis");
        } catch (com.msoft.mbi.cube.limits.ReportLimitException e) {
            throw e;
        } catch (org.springframework.dao.DataAccessException e) {
            throw e;
        } catch (org.springframework.security.access.AccessDeniedException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * A row is a grand-total row when its FIRST cell is a spanning TOTAL cell
     * without a field. Detail rows also contain TOTAL cells for the
     * Acumulado/Média/Total columns, but those always carry a fieldId.
     */
    private static boolean isTotalRow(JsonNode row) {
        if (row == null || !row.isArray() || row.isEmpty()) return false;
        JsonNode first = row.get(0);
        JsonNode kind = first.get("kind");
        if (kind != null && "TOTAL".equals(kind.asText()) && first.get("fieldId") == null) return true;
        // Transition fallback for legacy class-based payloads.
        JsonNode className = first.get("className");
        return className != null && className.asText().contains("totGrl") && first.get("fieldId") == null;
    }

    private static void validateInput(AnalysisInput input) {
        if (input == null) throw new IllegalArgumentException("Analysis input is required");
        if (input.getFields() != null && input.getFields().size() > 128)
            throw new com.msoft.mbi.cube.limits.ReportLimitException("REPORT_FIELD_LIMIT");
        com.msoft.mbi.data.query.ReportInputValidator.validateFields(input.getFields());
        if (input.getPermissions() != null) {
            if (input.getPermissions().size() > 1000) throw new IllegalArgumentException("Too many permissions");
            for (var permission : input.getPermissions())
                if (permission == null || permission.getType() == null || permission.getLevel() == null)
                    throw new IllegalArgumentException("Invalid permission");
        }
    }

    private void savePermissions(BIIndEntity biIndEntity, AnalysisInput analysisInput) {
        List<BIUserGroupIndEntity> userGroupIndEntities =  buildUserGroupPermissions(analysisInput);
        this.userGroupIndService.saveAll(userGroupIndEntities);
        biIndEntity.setBiUserGroupIndicators(userGroupIndEntities);

        List<BIUserIndEntity> userIndEntities =  buildUserPermissions(analysisInput);
        this.userIndService.saveAll(userIndEntities);
        biIndEntity.setBiUserIndicators(userIndEntities);
    }

    List<BIUserGroupIndEntity> buildUserGroupPermissions(AnalysisInput analysisInput) {
        return analysisInput.getPermissions().stream()
                .filter(permissions -> permissions.getType().equals(PermissionType.GROUP))
                .map(permission ->
                        BIUserGroupIndEntity.builder()
                                .indicatorId(analysisInput.getId())
                                .userGroupId(permission.getGroupId())
                                .canEdit(permission.getLevel().equals(PermissionLevel.WRITE))
                                .build()
                ).toList();
    }

    List<BIUserIndEntity> buildUserPermissions(AnalysisInput analysisInput) {
        return analysisInput.getPermissions().stream()
                .filter(permissions -> permissions.getType().equals(PermissionType.USER))
                .map(permission ->
                        BIUserIndEntity.builder()
                                .indicatorId(analysisInput.getId())
                                .userId(permission.getUserId())
                                .canChange(permission.getLevel().equals(PermissionLevel.WRITE))
                                .favorite(permission.isFavorite())
                                .build()
                ).toList();
    }

    private BIIndEntity buildBIInd(AnalysisInput analysisInput) {

        int companyId = companyService.getCurrentUserCompanyId();
        if (analysisInput.getBiSearchClause() == null
                || analysisInput.getBiFromClause() == null
                || analysisInput.getBiWhereClause() == null) {
            throw new IllegalArgumentException("Search, from and where clauses are required");
        }
        BISearchClauseEntity biSearchClause = BISearchClauseEntity.builder()
                .sqlText(analysisInput.getBiSearchClause().getSqlText()).build();
        BIFromClauseEntity bIbiFromClause = BIFromClauseEntity.builder()
                .sqlText(analysisInput.getBiFromClause().getSqlText()).build();
        BIWhereClauseEntity biWhereClause = BIWhereClauseEntity.builder()
                .sqlText(analysisInput.getBiWhereClause().getSqlText()).build();

        return BIIndEntity.builder()
                .companyIdByCompany(BICompanyEntity.builder().id(companyId).build())
                .biAreaByArea(areaService.findById(analysisInput.getBiAreaByArea().getId()))
                .name(analysisInput.getName())
                .connectionId(UUID.fromString(analysisInput.getConnectionId()))
                .tableType(analysisInput.getTableType())
                .paginate(analysisInput.isPaginate())
                .defaultDisplay(analysisInput.getDefaultDisplay())
                .biSearchClause(biSearchClause)
                .biFromClause(bIbiFromClause)
                .biWhereClause(biWhereClause)
                .build();
    }

    private List<BIAnalysisFieldEntity> buildEntityFieldsFromFieldDto(List<FieldDTO> analysisFieldDTOS) {

        if (analysisFieldDTOS == null || analysisFieldDTOS.isEmpty()) {
            return Collections.emptyList();
        }

        return biAnalysisFieldToFieldDTOMapper.setDTOToEntity(analysisFieldDTOS);
    }

}

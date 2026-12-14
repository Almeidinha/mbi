package com.msoft.mbi.data.services.impl;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.*;
import com.msoft.mbi.data.api.data.inputs.AnalysisInput;
import com.msoft.mbi.data.api.data.exception.BIException;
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

        int currentUserId = this.userService.getCurrentUserId();
        biIndEntity.setLastUpdatedUser(currentUserId);

        biIndEntity.setTableType(analysisInput.getTableType());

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
        BIIndEntity saved = access.requireIndicator(dto.getCode(), false);
        if (!Objects.equals(saved.getConnectionId(), dto.getTenantId())) access.requireAdmin();
        access.requireConnection(dto.getTenantId());

        com.msoft.mbi.data.query.ReportInputValidator.validate(dto);

        try {

            BITenantEntity biTenant = tenantService.findById(dto.getTenantId());
            Indicator ind = indicatorMapper.dtoToIndicator(dto);

            ObjectNode table = reportExecutor.execute(ind,biTenant,report -> report.getJsonTable(true));

            ObjectNode resultNode = objectMapper.createObjectNode();
            resultNode.set("table", table);
            resultNode.set("indicator", objectMapper.valueToTree(dto));

            return resultNode;

        } catch (BIException e) {
            log.warn("Could not prepare indicator {}",dto.getCode(),e);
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

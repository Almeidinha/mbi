package com.msoft.mbi.data.query;

import com.msoft.mbi.data.api.dtos.indicators.*;
import com.msoft.mbi.data.api.dtos.filters.*;
import com.msoft.mbi.cube.limits.ReportLimitException;
import java.util.*;

/** Bounds nested DTO graphs before MapStruct or legacy interpreters recurse through them. */
public final class ReportInputValidator {
    private ReportInputValidator() { }
    public static void validate(IndicatorDTO dto) {
        if (dto == null || dto.getFields() == null || dto.getFields().isEmpty() || dto.getFields().size() > 128)
            throw new ReportLimitException("REPORT_FIELD_LIMIT");
        validateForMapping(dto);
        validateTableJoins(dto);
    }

    /**
     * Rejects Cartesian products: every table in the FROM clause must be joined
     * (referenced by alias) in the WHERE clause when more than one table is used.
     * Without this, disconnected fact tables produce astronomically large results
     * that run for minutes and then time out.
     */
    static void validateTableJoins(IndicatorDTO dto) {
        validateJoins(dto.getFromClause(), dto.getWhereClause());
    }

    /**
     * Rejects Cartesian products: every table in the FROM clause must be joined
     * (referenced by alias) in the WHERE clause when more than one table is used.
     */
    public static void validateJoins(String from, String whereClause) {
        if (from == null) return;
        String tablesPart = from.replaceFirst("(?i)^\\s*FROM\\s+", "").trim();
        if (tablesPart.isEmpty()) return;

        String[] entries = tablesPart.split("\\s*,\\s*");
        if (entries.length < 2) return;

        String where = whereClause == null ? "" : whereClause;
        List<String> unjoined = new ArrayList<>();
        for (String entry : entries) {
            String[] tokens = entry.trim().split("\\s+");
            if (tokens.length == 0) continue;
            String alias = tokens[tokens.length - 1];
            boolean joined = java.util.regex.Pattern
                    .compile("\\b" + java.util.regex.Pattern.quote(alias) + "\\.")
                    .matcher(where).find();
            if (!joined) unjoined.add(alias);
        }

        if (!unjoined.isEmpty()) {
            throw new com.msoft.mbi.data.services.AnalysisValidationException("Missing relation for table(s) " + String.join(", ", unjoined)
                    + ". Add the join in Relations to avoid a cartesian product.");
        }
    }

    public static void validateForMapping(IndicatorDTO dto) {
        if (dto == null) throw new IllegalArgumentException("Indicator input is required");
        if (dto.getFields() != null && dto.getFields().size() > 128)
            throw new ReportLimitException("REPORT_FIELD_LIMIT");
        List<FieldDTO> fields = new ArrayList<>(dto.getFields() == null ? List.of() : dto.getFields());
        for (String clause : Arrays.asList(dto.getFromClause(),dto.getWhereClause(),dto.getFixedConditionClause(),
                dto.getDimensionFilters(),dto.getMetricFilters(),dto.getMetricSqlFilters()))
            if (clause != null && clause.length() > 65_536) throw new ReportLimitException("REPORT_QUERY_LIMIT");
        if (dto.getColorAlerts() != null && dto.getColorAlerts().getColorAlertList() != null) {
            if (dto.getColorAlerts().getColorAlertList().size() > 128) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            for (var alert : dto.getColorAlerts().getColorAlertList()) {
                if (alert == null) throw new IllegalArgumentException("Null color alert");
                if (alert.getFirstField() != null) fields.add(alert.getFirstField());
                if (alert.getSecondField() != null) fields.add(alert.getSecondField());
            }
        }
        if (dto.getPartialTotalizations() != null && dto.getPartialTotalizations().getTotalizationList() != null) {
            if (dto.getPartialTotalizations().getTotalizationList().size() > 128) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            long cells = 0;
            for (var total : dto.getPartialTotalizations().getTotalizationList()) {
                if (total == null) throw new IllegalArgumentException("Null partial totalization");
                if (total.getField() != null) fields.add(total.getField());
                if (total.getValues() != null) for (var row : total.getValues()) {
                    if (row == null) continue;
                    cells += row.length;
                    if (cells > 100_000) throw new ReportLimitException("REPORT_CELL_LIMIT");
                    for (Object value : row) if (value instanceof String text && text.length() > 16_384)
                        throw new ReportLimitException("REPORT_VALUE_LIMIT");
                }
            }
        }
        collectFilterFields(dto.getFilters(), fields);
        validateFields(fields);
    }

    public static void validateFilters(FiltersDTO filters) {
        List<FieldDTO> fields = new ArrayList<>();
        collectFilterFields(filters, fields);
        validateFields(fields);
        validateFunctionFilters(filters == null ? null : filters.getFiltersFunction());
    }

    private static void validateFunctionFilters(com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO filtersFunction) {
        if (filtersFunction == null || filtersFunction.getFilters() == null) {
            return;
        }
        if (filtersFunction.getFilters().size() > 2) {
            throw new IllegalArgumentException("At most one sequence and one accumulated filter are allowed");
        }
        List<FieldDTO> fields = new ArrayList<>();
        for (com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO filter : filtersFunction.getFilters()) {
            if (filter == null || filter.getOperator() == null || filter.getOperator().getSymbol() == null) {
                throw new IllegalArgumentException("A filter operator is required");
            }
            validateText(filter.getOperator().getSymbol());
            validateText(filter.getValue());
            if (filter.getType() == com.msoft.mbi.data.api.data.filters.FilterFunction.ACCUMULATED_FILTER) {
            throw new IllegalArgumentException("The accumulated filter is not supported yet");
        }
            if (filter.getField() != null) {
                fields.add(filter.getField());
            }
        }
        validateFields(fields);
    }

    public static void validateFilterInput(com.msoft.mbi.data.api.data.inputs.FilterBuilderInput input) {
        if (input == null || input.getFilters() == null || input.getField() == null)
            throw new IllegalArgumentException("Filters and field are required");
        if (input.getLink() == null || input.getLink().isBlank() || input.getLink().length() > 256
                || !input.getLink().matches("[0-9]+(-[0-9]+){0,32}"))
            throw new IllegalArgumentException("A valid filter link is required");
        validateFilters(input.getFilters());
        validateFields(List.of(input.getField()));
        for (String text : Arrays.asList(input.getValue(), input.getLink(), input.getConnector(), input.getOperator()))
            validateText(text);
    }

    private static void collectFilterFields(FiltersDTO filters, List<FieldDTO> fields) {
        if (filters == null) return;
        record Node(DimensionFilterDTO filter, int depth) { }
        ArrayDeque<Node> nodes = new ArrayDeque<>();
        if (filters.getDimensionFilter() != null) nodes.add(new Node(filters.getDimensionFilter(), 0));
        int count = 0;
        while (!nodes.isEmpty()) {
            Node node = nodes.remove();
            if (++count > 500 || node.depth() > 32) throw new ReportLimitException("REPORT_FILTER_LIMIT");
            if (node.filter() == null) throw new IllegalArgumentException("Null filter node");
            validateCondition(node.filter().getCondition(), fields);
            validateText(node.filter().getConnector());
            validateText(node.filter().getMacroIncrement());
            if (node.filter().getMacroField() != null) fields.add(node.filter().getMacroField());
            if (node.filter().getFilters() != null) {
                if (nodes.size() + count + node.filter().getFilters().size() > 500)
                    throw new ReportLimitException("REPORT_FILTER_LIMIT");
                for (var child : node.filter().getFilters()) nodes.add(new Node(child, node.depth() + 1));
            }
        }
        for (List<MetricFilterDTO> metrics : Arrays.asList(filters.getMetricFilters(), filters.getMetricSqlFilter())) {
            if (metrics == null) continue;
            if (metrics.size() > 500) throw new ReportLimitException("REPORT_FILTER_LIMIT");
            for (var filter : metrics) {
                if (filter == null) throw new IllegalArgumentException("Null metric filter");
                validateCondition(filter.getCondition(), fields);
            }
        }
    }

    private static void validateCondition(ConditionDTO condition, List<FieldDTO> fields) {
        if (condition == null) return;
        if (condition.getField() != null) fields.add(condition.getField());
        validateText(condition.getValue());
        validateText(condition.getSqlValue());
        if (condition.getParameterValues() != null) {
            if (condition.getParameterValues().size() > 2000) throw new ReportLimitException("REPORT_PARAMETER_LIMIT");
            condition.getParameterValues().forEach(ReportInputValidator::validateText);
        }
        if (condition.getValuesMap() != null) {
            if (condition.getValuesMap().size() > 2000) throw new ReportLimitException("REPORT_PARAMETER_LIMIT");
            for (Object value : condition.getValuesMap().values()) {
                if (value instanceof String text) validateText(text);
                else if (value != null && !(value instanceof Number) && !(value instanceof Boolean))
                    throw new IllegalArgumentException("Filter values must be scalar");
            }
        }
    }

    private static void validateText(String text) {
        if (text != null && text.length() > 16_384) throw new ReportLimitException("REPORT_VALUE_LIMIT");
    }

    /** Count expanded visits too: a small shared DAG can otherwise expand exponentially in MapStruct. */
    public static void validateFields(List<FieldDTO> fields) {
        if (fields == null) return;
        if (fields.size() > 1024) throw new ReportLimitException("REPORT_FIELD_LIMIT");
        record Node(FieldDTO field, int depth, boolean exit) { }
        ArrayDeque<Node> nodes = new ArrayDeque<>();
        for (FieldDTO field : fields) nodes.push(new Node(field, 0, false));
        Set<FieldDTO> active = Collections.newSetFromMap(new IdentityHashMap<>());
        int visits = 0;
        while (!nodes.isEmpty()) {
            Node node = nodes.pop();
            FieldDTO field = node.field();
            if (field == null) throw new IllegalArgumentException("Null report field");
            if (node.exit()) { active.remove(field); continue; }
            if (!active.add(field)) throw new IllegalArgumentException("Cyclic field graph");
            if (++visits > 2048 || node.depth() > 32) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            if (field.getNumDecimalPositions() < 0 || field.getNumDecimalPositions() > 18)
                throw new IllegalArgumentException("Decimal positions must be between 0 and 18");
            for (String text : Arrays.asList(field.getName(), field.getTitle(), field.getNickname(), field.getTableNickname(), field.getDateMask()))
                validateText(text);
            nodes.push(new Node(field, node.depth(), true));
            if (field.getDependentCalculatedFields() != null) {
                if (field.getDependentCalculatedFields().size() > 128)
                    throw new ReportLimitException("REPORT_FIELD_LIMIT");
                for (FieldDTO child : field.getDependentCalculatedFields()) nodes.push(new Node(child, node.depth() + 1, false));
            }
        }
    }
}

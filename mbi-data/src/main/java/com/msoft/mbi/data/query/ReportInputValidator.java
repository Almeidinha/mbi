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
        List<FieldDTO> fields = new ArrayList<>(dto.getFields());
        for (String clause : Arrays.asList(dto.getFromClause(),dto.getWhereClause(),dto.getFixedConditionClause(),
                dto.getDimensionFilters(),dto.getMetricFilters(),dto.getMetricSqlFilters()))
            if (clause != null && clause.length() > 65_536) throw new ReportLimitException("REPORT_QUERY_LIMIT");
        if (dto.getColorAlerts() != null && dto.getColorAlerts().getColorAlertList() != null) {
            if (dto.getColorAlerts().getColorAlertList().size() > 128) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            for (var alert : dto.getColorAlerts().getColorAlertList()) {
                if (alert.getFirstField() != null) fields.add(alert.getFirstField());
                if (alert.getSecondField() != null) fields.add(alert.getSecondField());
            }
        }
        if (dto.getPartialTotalizations() != null && dto.getPartialTotalizations().getTotalizationList() != null) {
            if (dto.getPartialTotalizations().getTotalizationList().size() > 128) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            long cells = 0;
            for (var total : dto.getPartialTotalizations().getTotalizationList()) {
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
        if (dto.getFilters() != null) {
            record Node(DimensionFilterDTO filter,int depth) { }
            ArrayDeque<Node> nodes = new ArrayDeque<>();
            if (dto.getFilters().getDimensionFilter() != null) nodes.add(new Node(dto.getFilters().getDimensionFilter(),0));
            int count = 0;
            while (!nodes.isEmpty()) {
                Node node = nodes.remove();
                if (++count > 500 || node.depth > 32) throw new ReportLimitException("REPORT_FILTER_LIMIT");
                if (node.filter == null) throw new IllegalArgumentException("Null filter node");
                if (node.filter.getCondition() != null && node.filter.getCondition().getField() != null) fields.add(node.filter.getCondition().getField());
                if (node.filter.getMacroField() != null) fields.add(node.filter.getMacroField());
                if (node.filter.getFilters() != null)
                    for (var child : node.filter.getFilters()) nodes.add(new Node(child,node.depth + 1));
            }
            for (List<MetricFilterDTO> filters : Arrays.asList(dto.getFilters().getMetricFilters(),dto.getFilters().getMetricSqlFilter())) {
                if (filters == null) continue;
                if (filters.size() > 500) throw new ReportLimitException("REPORT_FILTER_LIMIT");
                for (var filter : filters) if (filter != null && filter.getCondition() != null && filter.getCondition().getField() != null)
                    fields.add(filter.getCondition().getField());
            }
        }
        java.util.IdentityHashMap<FieldDTO,Integer> depths = new java.util.IdentityHashMap<>();
        fields.forEach(field -> depths.put(field,0));
        Set<FieldDTO> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int index = 0; index < fields.size(); index++) {
            FieldDTO field = fields.get(index);
            if (field == null) throw new IllegalArgumentException("Null report field");
            int depth = depths.getOrDefault(field,0);
            if (depth > 32) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            if (!seen.add(field)) continue;
            if (seen.size() > 1024) throw new ReportLimitException("REPORT_FIELD_LIMIT");
            if (field.getNumDecimalPositions() < 0 || field.getNumDecimalPositions() > 18)
                throw new IllegalArgumentException("Decimal positions must be between 0 and 18");
            for (String text : Arrays.asList(field.getName(),field.getTitle(),field.getNickname(),field.getTableNickname(),field.getDateMask()))
                if (text != null && text.length() > 16_384) throw new ReportLimitException("REPORT_VALUE_LIMIT");
            if (field.getDependentCalculatedFields() != null) {
                if (fields.size() + field.getDependentCalculatedFields().size() > 2048) throw new ReportLimitException("REPORT_FIELD_LIMIT");
                for (FieldDTO child : field.getDependentCalculatedFields()) {
                    if (child == field) throw new IllegalArgumentException("Cyclic field graph");
                    depths.putIfAbsent(child,depth + 1);
                    fields.add(child);
                }
            }
        }
    }
}

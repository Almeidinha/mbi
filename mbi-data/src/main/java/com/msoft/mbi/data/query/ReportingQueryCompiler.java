package com.msoft.mbi.data.query;

import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.filters.*;
import com.msoft.mbi.data.api.data.indicator.*;
import com.msoft.mbi.data.api.data.util.BIMacro;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.security.ReadOnlySql;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;

@Component
@RequiredArgsConstructor
public class ReportingQueryCompiler {
    private final AccessPolicy access;
    private static final Set<String> AGGREGATES = Set.of("SUM","AVG","MIN","MAX","COUNT");
    private static final DateTimeFormatter LEGACY_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_PARAMETERS = 2_000;
    private static final int MAX_SQL = 65_536;

    public BoundQuery compile(Indicator indicator) throws BIException {
        if (indicator.getFields() == null || indicator.getFields().isEmpty() || indicator.getFields().size() > 128)
            throw new IllegalArgumentException("Reporting requires between 1 and 128 fields");
        if (indicator.getRestrictions() != null && (!indicator.getRestrictions().getRestricoes().isEmpty() || !indicator.getRestrictions().getRestricoesIndicador().isEmpty()))
            throw new IllegalArgumentException("Legacy restriction SQL must be migrated before execution");
        Set<Integer> ids = new HashSet<>();
        for (Field field : indicator.getFields()) {
            if (field == null || !ids.add(field.getFieldId()))
                throw new IllegalArgumentException("Reporting fields need distinct ids");
        }
        validateExpressions(indicator);
        indicator.setClauses();
        List<Object> parameters = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        structure(sql, indicator.getSearchClause());
        structure(sql, indicator.getFromClause());
        structure(sql, indicator.getWhereClause() == null || indicator.getWhereClause().isBlank() ? "WHERE 1=1" : indicator.getWhereClause());
        structure(sql, indicator.getFixedConditionClause());
        Filters filters = indicator.getFilters();
        if (filters != null) {
            String dimension = dimension(filters.getDimensionFilter(),indicator,parameters,0,new int[]{0});
            if (!dimension.isEmpty()) sql.append("\nAND ").append(dimension);
            appendMetrics(sql, filters.getMetricSqlFilter(),indicator,parameters,false);
        }
        structure(sql,indicator.getGroupClause());
        if (filters != null) appendMetrics(sql,filters.getMetricFilters(),indicator,parameters,true);
        structure(sql,indicator.getOrderClause());
        if (sql.length() > MAX_SQL) throw new IllegalArgumentException("Reporting SQL is too large");
        String template = sql.toString();
        if (indicator.getDatabaseType() == com.msoft.mbi.model.support.DatabaseType.OPENEDGE)
            template = com.msoft.mbi.data.api.data.util.BIUtil.quoteSQLString(template,"\"");
        ReadOnlySql.validate(template);
        return new BoundQuery(template,parameters);
    }

    private void structure(StringBuilder sql,String clause) {
        if (clause == null || clause.isBlank()) return;
        // Structural SQL is administrator-authored. Unbound placeholders are never guessed/replaced.
        if (SqlPlaceholders.count(clause) != 0) throw new IllegalArgumentException("Unbound placeholder in reporting SQL structure");
        if (clause.length() > MAX_SQL) throw new IllegalArgumentException("Reporting SQL is too large");
        sql.append('\n').append(clause.trim());
    }

    private String dimension(DimensionFilter filter, Indicator indicator,List<Object> values,int depth,int[] nodes) throws BIException {
        if (filter == null) return "";
        if (depth > 32 || ++nodes[0] > 500) throw new IllegalArgumentException("Filter tree is too large");
        if (filter.isMacro()) {
            Field field = canonical(filter.getMacroField(),indicator);
            BIMacro macro = new BIMacros().getMacroById(filter.getMacro().getId());
            if (macro == null || !Objects.equals(macro.getFieldType(),field.getDataType()))
                throw new IllegalArgumentException("Invalid reporting macro for this field type");
            if ("D".equals(macro.getFieldType())) {
                DimensionFilter expanded = new MacroFilterDateFactory(field,macro,filter.getMacroIncrement(),filter.getOperator()).getDimensionFilter();
                if (expanded.getCondition() == null && (expanded.getFilters() == null || expanded.getFilters().isEmpty()))
                    throw new IllegalArgumentException("Unsupported date macro");
                return dimension(expanded,indicator,values,depth + 1,nodes);
            }
            var user = access.currentUser();
            String value = switch (macro.getId()) {
                case BIMacro.LOGIN_USUARIO_LOGADO, BIMacro.EMAIL_USUARIO_LOGADO -> user.getEmail();
                case BIMacro.NOME_USUARIO_LOGADO -> user.getFirstName();
                default -> throw new IllegalArgumentException("Unknown reporting macro");
            };
            return field.getSqlExpressionWithoutNickName() + " = " + parameter(value,values);
        }
        if (filter.getCondition() != null) return condition(filter.getCondition(),indicator,values,false);
        if (filter.getFilters() == null || filter.getFilters().isEmpty()) return "";
        String connector = filter.getConnector().toUpperCase(Locale.ROOT);
        if (connector.isEmpty() && filter.getFilters().size() == 1) connector = "AND";
        if (!Set.of("AND","OR").contains(connector)) throw new IllegalArgumentException("Invalid filter connector");
        List<String> children = new ArrayList<>();
        for (DimensionFilter child : filter.getFilters()) {
            String fragment = dimension(child,indicator,values,depth + 1,nodes);
            if (!fragment.isEmpty()) children.add(fragment);
        }
        return children.isEmpty() ? "" : "(" + String.join(" " + connector + " ",children) + ")";
    }

    private void appendMetrics(StringBuilder sql,List<? extends MetricFilter> filters,Indicator indicator,List<Object> values,boolean aggregated) {
        if (filters == null || filters.isEmpty()) return;
        if (filters.size() > 500) throw new IllegalArgumentException("Too many metric filters");
        List<String> clauses = new ArrayList<>();
        for (MetricFilter filter : filters) clauses.add(condition(filter.getCondition(),indicator,values,aggregated));
        sql.append(aggregated ? "\nHAVING " : "\nAND ").append(String.join(" AND ",clauses));
    }

    private String condition(Condition condition,Indicator indicator,List<Object> values,boolean aggregate) {
        if (condition == null || condition.getOperator() == null || condition.getOperator().getSymbol() == null) throw new IllegalArgumentException("Incomplete filter");
        Field field = canonical(condition.getField(),indicator);
        String expression = field.getSqlExpressionWithoutNickName();
        if (aggregate) {
            String function = field.getAggregationType() == null ? "SUM" : field.getAggregationType().toUpperCase(Locale.ROOT);
            if (function.isBlank() || function.equals("EMPTY")) function = "SUM";
            if ((function.equals("COUNT(DISTINCT)") || function.equals("COUNT_DIST"))) expression = "COUNT(DISTINCT " + expression + ")";
            else {
                if (!AGGREGATES.contains(function)) throw new IllegalArgumentException("Invalid metric aggregate");
                expression = function + "(" + expression + ")";
            }
        }
        String operator = condition.getOperator().getSymbol().toLowerCase(Locale.ROOT).trim();
        operator = switch (operator) {
            case "in", "in(" -> "=";
            case "not in", "not in(", "!=" -> "<>";
            case "not like" -> "notlike";
            default -> operator;
        };
        String raw = condition.getValue();
        if (condition.getParameterValues() == null && (raw == null || raw.equalsIgnoreCase("null"))) {
            if (!Set.of("=","<>","is","is not").contains(operator)) throw new IllegalArgumentException("Invalid NULL filter");
            return expression + (operator.equals("=") || operator.equals("is") ? " IS NULL" : " IS NOT NULL");
        }
        List<String> items = condition.getParameterValues() != null ? condition.getParameterValues() : FilterValues.parse(raw);
        if (items.isEmpty() || items.stream().anyMatch(Objects::isNull)) throw new IllegalArgumentException("A filter needs non-null values");
        if (Set.of("=","<>","in(","not in(").contains(operator)) {
            List<String> placeholders = new ArrayList<>();
            for (String item : items) placeholders.add(parameter(typed(item,field),values));
            return expression + (operator.equals("<>") || operator.equals("not in(") ? " NOT IN (" : " IN (") + String.join(",",placeholders) + ")";
        }
        if (operator.equals("between")) {
            if (items.size() != 2) throw new IllegalArgumentException("BETWEEN requires two values");
            return expression + " BETWEEN " + parameter(typed(items.get(0),field),values) + " AND " + parameter(typed(items.get(1),field),values);
        }
        if (items.size() != 1) throw new IllegalArgumentException("This operator requires one value");
        if (Set.of("like","notlike","like%").contains(operator)) {
            if (!"S".equals(field.getDataType())) throw new IllegalArgumentException("LIKE requires a text field");
            String text = items.get(0);
            // Preserve explicit legacy wildcard patterns; UI contains/starts-with values get their documented pattern.
            if (!text.contains("%") && !text.contains("_")) text = operator.equals("like%") ? text + "%" : "%" + text + "%";
            return expression + (operator.equals("notlike") ? " NOT LIKE " : " LIKE ") + parameter(text,values);
        }
        if (!Set.of(">",">=","<","<=").contains(operator)) throw new IllegalArgumentException("Unsupported filter operator");
        return expression + " " + operator + " " + parameter(typed(items.get(0),field),values);
    }

    private void validateExpressions(Indicator indicator) {
        Map<Integer,Field> fields = new HashMap<>();
        indicator.getFields().forEach(field -> fields.put(field.getFieldId(),field));
        Set<Integer> done = new HashSet<>(), visiting = new HashSet<>();
        for (Field field : fields.values()) visit(field,fields,done,visiting);
    }
    private void visit(Field field,Map<Integer,Field> fields,Set<Integer> done,Set<Integer> visiting) {
        if (done.contains(field.getFieldId())) return;
        if (!visiting.add(field.getFieldId())) throw new IllegalArgumentException("Cyclic calculated field dependency");
        if (field.getName() == null || field.getName().length() > 16_384) throw new IllegalArgumentException("Invalid reporting field expression");
        if (field.getDelegateOrder() != null && (field.getDelegateOrder() != 0 || fields.containsKey(0))) {
            Field ordering = fields.get(field.getDelegateOrder());
            if (ordering == null) throw new IllegalArgumentException("Unknown ordering field dependency");
            visit(ordering,fields,done,visiting);
        }
        var references = java.util.regex.Pattern.compile("#\\$(\\d+)\\$!").matcher(field.getName());
        while (references.find()) {
            Field referenced = fields.get(Integer.parseInt(references.group(1)));
            if (referenced == null) throw new IllegalArgumentException("Unknown calculated field dependency");
            visit(referenced,fields,done,visiting);
        }
        visiting.remove(field.getFieldId()); done.add(field.getFieldId());
    }

    private Field canonical(Field supplied,Indicator indicator) {
        if (supplied == null) throw new IllegalArgumentException("A filter field is required");
        return indicator.getFields().stream().filter(field -> Objects.equals(field.getFieldId(),supplied.getFieldId()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Filter field does not belong to this indicator"));
    }
    private Object typed(String value,Field field) {
        try {
            return switch (field.getDataType()) {
                case "S" -> value;
                case "N" -> {
                    if (value.length() > 128) throw new IllegalArgumentException("Numeric value is too large");
                    BigDecimal number = new BigDecimal(value);
                    if (number.precision() > 38 || number.scale() > 18 || number.scale() < -38
                            || number.precision() - (long) number.scale() > 38)
                        throw new IllegalArgumentException("Numeric value is out of range");
                    yield number;
                }
                case "D" -> Date.valueOf(value.contains("/") ? LocalDate.parse(value,LEGACY_DATE) : LocalDate.parse(value));
                default -> throw new IllegalArgumentException("Unsupported parameter data type");
            };
        } catch (RuntimeException invalid) { throw new IllegalArgumentException("Invalid typed filter value"); }
    }
    private String parameter(Object value,List<Object> parameters) {
        if (parameters.size() >= MAX_PARAMETERS) throw new IllegalArgumentException("Too many reporting parameters");
        if (value instanceof String text && text.length() > 16_384) throw new IllegalArgumentException("Filter value is too large");
        parameters.add(value);
        return "?";
    }
}

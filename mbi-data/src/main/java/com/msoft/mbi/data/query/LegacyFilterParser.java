package com.msoft.mbi.data.query;

import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.filters.*;
import com.msoft.mbi.data.api.data.indicator.*;
import java.util.*;
import java.util.regex.Pattern;

/** Parses only the historical filter grammar; it never executes or accepts free-form predicates. */
public final class LegacyFilterParser {
    private static final Pattern OPERATOR = Pattern.compile("(?is)^(NOT\\s+IN|IN|IS\\s+NOT|IS|NOT\\s+LIKE|LIKE%?|BETWEEN|>=|<=|<>|!=|=|>|<)\\s*(.*)$");
    private LegacyFilterParser() { }

    public static DimensionFilter dimension(String sql,Indicator indicator) throws BIException {
        return dimension(sql,indicator,0,new int[]{0});
    }
    private static DimensionFilter dimension(String sql,Indicator indicator,int depth,int[] nodes) throws BIException {
        if (depth > 32 || ++nodes[0] > 500) throw new IllegalArgumentException("Saved filter is too large");
        sql = strip(sql.replaceFirst("(?i)^\\s*AND\\s+", "").trim());
        for (String connector : List.of("OR","AND")) {
            List<String> parts = split(sql,connector);
            if (parts.size() > 1) {
                DimensionFilterJDBC group = new DimensionFilterJDBC();
                group.setConnector(connector);
                for (String part : parts) group.addDimensionFilter(dimension(part,indicator,depth + 1,nodes));
                return group;
            }
        }
        Parsed condition = condition(sql,indicator);
        DimensionFilter filter = FilterFactory.createDimensionFilter(condition.field,condition.operator,condition.value);
        if (!filter.isMacro() && filter.getCondition() != null) canonicalValues(filter.getCondition(),condition.value);
        return filter;
    }

    public static MetricFilters metrics(String sql,Indicator indicator) throws BIException {
        sql = sql.replaceFirst("(?i)^\\s*(HAVING|AND)\\s+", "").trim();
        List<String> parts = split(sql,"AND");
        if (parts.size() > 500) throw new IllegalArgumentException("Too many saved metric filters");
        MetricFilters filters = new MetricFilters();
        for (String part : parts) {
            Parsed condition = condition(strip(part),indicator);
            MetricFilter filter = FilterFactory.createMetricFilter(condition.field,condition.operator,condition.value);
            canonicalValues(filter.getCondition(),condition.value);
            filters.add(filter);
        }
        return filters;
    }

    private static void canonicalValues(Condition condition,String saved) throws BIException {
        if (saved.equalsIgnoreCase("null")) return;
        condition.setParameterValues(FilterValues.parseLegacy(saved));
        condition.setValue(String.join(";",condition.getParameterValues()));
        condition.setSqlValue(condition.formatSqlValue());
    }

    private record Parsed(Field field,String operator,String value) { }
    private static Parsed condition(String sql,Indicator indicator) {
        List<Field> fields = new ArrayList<>(indicator.getFields());
        fields.sort(Comparator.comparingInt((Field field) -> field.getSqlExpressionWithoutNickName().length()).reversed());
        for (Field field : fields) {
            List<String> names = new ArrayList<>(List.of(field.getSqlExpressionWithoutNickName(),"#$"+field.getFieldId()+"$!"));
            for (String function : List.of("SUM","AVG","MIN","MAX","COUNT"))
                names.add(function+"("+field.getSqlExpressionWithoutNickName()+")");
            for (String name : names) {
                if (!sql.regionMatches(true,0,name,0,name.length())) continue;
                String remainder = sql.substring(name.length()).trim();
                var matcher = OPERATOR.matcher(remainder);
                if (!matcher.matches()) continue;
                String operator = matcher.group(1).replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
                String value = matcher.group(2).trim();
                if (operator.equals("in") || operator.equals("not in")) {
                    if (!value.startsWith("(") || !value.endsWith(")")) throw new IllegalArgumentException("Invalid saved IN list");
                    value = value.substring(1,value.length() - 1).trim();
                    operator = operator.equals("in") ? "=" : "<>";
                    if (!value.startsWith("'")) value = value.replace(",",";");
                }
                if (operator.equals("is") || operator.equals("is not")) {
                    if (!value.equalsIgnoreCase("null")) throw new IllegalArgumentException("IS only supports NULL");
                    operator = operator.equals("is") ? "=" : "<>";
                }
                if (operator.equals("not like")) operator = "notlike";
                if (operator.equals("between")) {
                    var range = Pattern.compile("(?is)^(.+?)\\s+AND\\s+(.+)$").matcher(value);
                    if (!range.matches()) throw new IllegalArgumentException("Invalid saved BETWEEN range");
                    value = range.group(1).trim()+";"+range.group(2).trim();
                }
                return new Parsed(field,operator,value);
            }
        }
        throw new IllegalArgumentException("Saved filter must reference an indicator field and a supported operator");
    }

    static List<String> split(String sql,String connector) {
        List<String> parts = new ArrayList<>();
        int depth = 0, start = 0;
        boolean between = false;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '`' || c == '"') {
                char quote = c; boolean closed = false;
                for (i++; i < sql.length(); i++) {
                    if (sql.charAt(i) == quote) {
                        if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) { i++; continue; }
                        closed = true; break;
                    }
                }
                if (!closed) throw new IllegalArgumentException("Unterminated saved filter literal");
            } else if (c == '(') depth++;
            else if (c == ')') { if (--depth < 0) throw new IllegalArgumentException("Invalid saved filter grouping"); }
            else if (depth == 0 && Character.isLetter(c)) {
                int end = i;
                while (end < sql.length() && (Character.isLetterOrDigit(sql.charAt(end)) || sql.charAt(end) == '_')) end++;
                String word = sql.substring(i,end);
                if (word.equalsIgnoreCase("BETWEEN")) between = true;
                else if (word.equalsIgnoreCase("AND") && between) between = false;
                else if (word.equalsIgnoreCase(connector) && i > 0 && Character.isWhitespace(sql.charAt(i - 1))
                        && end < sql.length() && Character.isWhitespace(sql.charAt(end))) {
                    parts.add(sql.substring(start,i).trim()); start = end;
                }
                i = end - 1;
            }
        }
        if (depth != 0) throw new IllegalArgumentException("Invalid saved filter grouping");
        parts.add(sql.substring(start).trim());
        return parts;
    }
    private static String strip(String sql) {
        while (sql.startsWith("(") && sql.endsWith(")")) {
            int depth = 0; boolean outer = true; char quote = 0;
            for (int i = 0; i < sql.length(); i++) {
                char c = sql.charAt(i);
                if (quote != 0) {
                    if (c == quote) { if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) i++; else quote = 0; }
                } else if (c == '\'' || c == '`' || c == '"') quote = c;
                else if (c == '(') depth++;
                else if (c == ')' && --depth == 0 && i != sql.length() - 1) { outer = false; break; }
            }
            if (!outer) break;
            sql = sql.substring(1,sql.length() - 1).trim();
        }
        return sql;
    }
}

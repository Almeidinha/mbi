package com.msoft.mbi.data.query;

import com.msoft.mbi.data.api.data.filters.*;
import com.msoft.mbi.data.api.data.indicator.*;
import com.msoft.mbi.data.security.AccessPolicy;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportingQueryCompilerTest {
    AccessPolicy access = mock(AccessPolicy.class);
    ReportingQueryCompiler compiler = new ReportingQueryCompiler(access);
    Indicator indicator() throws Exception {
        Indicator indicator = new Indicator();
        indicator.setFromClause("FROM sales s"); indicator.setWhereClause("WHERE 1=1");
        indicator.setFields(new ArrayList<>(List.of(field(1,"name","S","D"),field(2,"amount","N","M"),field(3,"day","D","D"))));
        return indicator;
    }
    Field field(int id,String name,String type,String kind) {
        Field field = new Field(); field.setFieldId(id); field.setName(name); field.setTitle(name); field.setNickname(name);
        field.setTableNickname("s"); field.setDataType(type); field.setFieldType(kind); field.setDefaultField("S");
        field.setAggregationType(kind.equals("M") ? "SUM" : "EMPTY");
        return field;
    }
    Condition condition(Field field,String operator,String... values) {
        TextCondition condition = new TextCondition(); condition.setField(field); condition.setOperator(new Operator(operator));
        condition.setParameterValues(List.of(values)); return condition;
    }
    DimensionFilter dimension(Condition condition) { DimensionTextFilter node = new DimensionTextFilter(); node.setCondition(condition); return node; }

    @Test void hostileStringsAreExactBoundDataRatherThanSql() throws Exception {
        Indicator report = indicator();
        String attack = "O'Brien'); DROP TABLE sales; -- $1\\? AND OR";
        report.getFilters().setDimensionFilter(dimension(condition(report.getFields().get(0),"=",attack)));
        BoundQuery query = compiler.compile(report);
        assertFalse(query.sql().contains(attack)); assertTrue(query.sql().contains("s.name IN (?)"));
        assertEquals(List.of(attack),query.parameters());
        PreparedStatement statement = mock(PreparedStatement.class); query.bind(statement);
        verify(statement).setString(1,attack);
    }
    @Test void parametersFollowSqlOrderAcrossGroupsWhereAndHaving() throws Exception {
        Indicator report = indicator(); Field name = report.getFields().get(0), amount = report.getFields().get(1), date = report.getFields().get(2);
        DimensionTextFilter group = new DimensionTextFilter(); group.setConnector("OR");
        group.setFilters(List.of(dimension(condition(name,"=","A","B")),dimension(condition(date,">=","2026-01-01"))));
        report.getFilters().setDimensionFilter(group);
        MetricTextFilter where = new MetricTextFilter(); where.setCondition(condition(amount,">","1.25"));
        report.getFilters().setMetricSqlFilter(List.of(where));
        MetricFilters having = new MetricFilters(); MetricTextFilter total = new MetricTextFilter(); total.setCondition(condition(amount,">=","50")); having.add(total);
        report.getFilters().setMetricFilters(having);
        BoundQuery query = compiler.compile(report);
        assertEquals(List.of("A","B",java.sql.Date.valueOf("2026-01-01"),new BigDecimal("1.25"),new BigDecimal("50")),query.parameters());
        assertTrue(query.sql().indexOf("s.amount > ?") < query.sql().indexOf("GROUP BY"));
        assertTrue(query.sql().indexOf("HAVING") > query.sql().indexOf("GROUP BY"));
        PreparedStatement statement = mock(PreparedStatement.class); query.bind(statement);
        verify(statement).setDate(3,java.sql.Date.valueOf("2026-01-01")); verify(statement).setBigDecimal(4,new BigDecimal("1.25"));
    }
    @Test void savedListsPreserveQuotesConnectorsAndNullSemantics() throws Exception {
        Indicator report = indicator();
        report.setDimensionFilters("(s.name IN ('O''Brien','A AND B') OR s.name IS NULL)");
        BoundQuery query = compiler.compile(report);
        assertEquals(List.of("O'Brien","A AND B"),query.parameters());
        assertTrue(query.sql().contains("IS NULL"));
    }
    @Test void quotedQuestionMarksAreNotMistakenForPlaceholders() throws Exception {
        Indicator report = indicator(); report.setWhereClause("WHERE s.name <> '?' ");
        assertEquals(0,compiler.compile(report).parameters().size());
        report.setWhereClause("WHERE s.name = ?");
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
    }
    @Test void usesCanonicalFieldsAndRejectsNumericInjection() throws Exception {
        Indicator report = indicator(); Field forged = field(1,"evil FROM users --","S","D");
        report.getFilters().setDimensionFilter(dimension(condition(forged,"=","value")));
        assertTrue(compiler.compile(report).sql().contains("s.name IN (?)"));
        assertFalse(compiler.compile(report).sql().contains("evil"));
        report.getFilters().setDimensionFilter(dimension(condition(report.getFields().get(1),">","1 OR 1=1")));
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
    }
    @Test void rejectsInvalidDatesAndOperatorsAndBoundsParameters() throws Exception {
        Indicator report = indicator();
        report.getFilters().setDimensionFilter(dimension(condition(report.getFields().get(2),"=","31/02/2026")));
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
        report.getFilters().setDimensionFilter(dimension(condition(report.getFields().get(0),"= 1 OR","x")));
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
        Condition condition = condition(report.getFields().get(0),"=","x"); condition.setParameterValues(Collections.nCopies(2001,"x"));
        report.getFilters().setDimensionFilter(dimension(condition));
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
    }
    @Test void legacyBetweenAndHavingCompileToTypedParameters() throws Exception {
        Indicator report = indicator();
        report.setDimensionFilters("s.day BETWEEN '2026-01-01' AND '2026-01-31' AND s.name LIKE '%AND%'");
        report.setMetricFilters("HAVING SUM(s.amount) >= 12.50 AND SUM(s.amount) < 99");
        BoundQuery query = compiler.compile(report);
        assertEquals(List.of(java.sql.Date.valueOf("2026-01-01"),java.sql.Date.valueOf("2026-01-31"),"%AND%",new BigDecimal("12.50"),new BigDecimal("99")),query.parameters());
    }
    @Test void mismatchedParameterCountFailsBeforeJdbc() {
        assertThrows(IllegalArgumentException.class,() -> new BoundQuery("SELECT ?",List.of()));
    }
    @Test void rejectsExpressionCyclesAndExtremeNumericExponentsBeforeAllocation() throws Exception {
        Indicator report = indicator();
        report.getFields().get(0).setName("#$1$! + 1"); report.getFields().get(0).setExpression(true);
        var cycle = assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
        assertTrue(cycle.getMessage().contains("Cyclic"));
        Indicator numberReport = indicator();
        numberReport.getFilters().setDimensionFilter(dimension(condition(numberReport.getFields().get(1),">","1e1000000000")));
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(numberReport));
    }
    @Test void dateAndAuthenticatedUserMacrosProduceBoundValues() throws Exception {
        Indicator report = indicator();
        DimensionTextFilter macro = new DimensionTextFilter();
        var today = new BIMacros().getMacroById(com.msoft.mbi.data.api.data.util.BIMacro.HOJE);
        macro.setMacro(today,report.getFields().get(2)); report.getFilters().setDimensionFilter(macro);
        BoundQuery date = compiler.compile(report);
        assertEquals(1,date.parameters().size()); assertInstanceOf(java.sql.Date.class,date.parameters().get(0));
        var user = new com.msoft.mbi.model.BIUserEntity(); user.setEmail("O'Brien@test.invalid");
        when(access.currentUser()).thenReturn(user);
        macro.setMacro(new BIMacros().getMacroById(com.msoft.mbi.data.api.data.util.BIMacro.EMAIL_USUARIO_LOGADO),report.getFields().get(0));
        BoundQuery text = compiler.compile(report);
        assertEquals(List.of(user.getEmail()),text.parameters()); assertFalse(text.sql().contains(user.getEmail()));
    }
    @Test void savedIdentifierWordsDoNotBecomeLogicalOperators() throws Exception {
        Indicator report = indicator(); report.getFields().get(0).setName("name_between_values");
        report.setDimensionFilters("s.name_between_values = 'A' AND s.amount >= 10");
        assertEquals(List.of("A",new BigDecimal("10")),compiler.compile(report).parameters());
    }
    @Test void acceptsZeroFieldIdsButRejectsTheirOrderingCycles() throws Exception {
        Indicator report = indicator(); report.getFields().get(0).setFieldId(0);
        assertDoesNotThrow(() -> compiler.compile(report));
        report.getFields().get(0).setDelegateOrder(0);
        assertThrows(IllegalArgumentException.class,() -> compiler.compile(report));
    }
}

package com.msoft.mbi;

import tools.jackson.databind.ObjectMapper;
import com.msoft.mbi.data.api.dtos.filters.*;
import com.msoft.mbi.data.api.dtos.indicators.*;
import com.msoft.mbi.data.repositories.BITenantRepository;
import com.msoft.mbi.model.BITenantEntity;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="MBI_INTEGRATION_TEST",matches="true")
@SpringBootTest(properties={"mbi.reporting.max-rows=3","mbi.reporting.max-dimensions=30",
        "mbi.reporting.max-metric-cells=1000","mbi.reporting.max-output-cells=2000",
        "mbi.reporting.max-value-characters=64","mbi.reporting.processing-timeout-millis=5000"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username="reporter@test.invalid",authorities="ADMIN")
class ReportingIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired BITenantRepository connections;
    @Autowired com.msoft.mbi.data.query.ReportSettings settings;
    @Value("${spring.datasource.url}") String url;
    @Value("${spring.datasource.username}") String username;
    @Value("${spring.datasource.password}") String password;
    UUID connectionId;
    static final String ATTACK = "' OR 1=1; DROP TABLE report_sales; --";

    @BeforeEach void setup() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS report_sales(name VARCHAR(500),amount DECIMAL(12,2),day DATE)");
        jdbc.update("DELETE FROM report_sales");
        for (String name : List.of("O'Brien","A AND B",ATTACK,"Other"))
            jdbc.update("INSERT INTO report_sales(name,amount,day) VALUES (?,12.50,'2026-01-15')",name);
        jdbc.update("INSERT INTO bi_user(id,first_name,email,password,is_active,user_group_id,company_id) VALUES (9301,'Reporter','reporter@test.invalid','unused',true,1,1)");
        BITenantEntity connection = new BITenantEntity();
        connection.setCompanyId(1); connection.setConnectionName("Reporting test"); connection.setDatabaseTypeValue(0);
        connection.setUrl(url.replace("127.0.0.1","localhost")); connection.setUsername(username); connection.setPassword(password); connection.setHost("localhost");
        connection.setDateFormat("yyyy-MM-dd"); connection.setDecimalSeparator(".");
        connectionId = connections.saveAndFlush(connection).getId();
        byte[] binary = java.nio.ByteBuffer.allocate(16).putLong(connectionId.getMostSignificantBits()).putLong(connectionId.getLeastSignificantBits()).array();
        jdbc.update("INSERT INTO bi_ind(id,name,company_id,connection_id,area_id,table_type,scheduled,default_graph,last_updated_user,is_frozen,uses_sequence,inherits_fields,inherits_restriction) VALUES (9301,'Reporting fixture',1,?,1,1,false,0,0,false,false,false,false)",binary);
    }
    @AfterEach void cleanup() {
        settings.setMaxDimensions(30); settings.setMaxMetricCells(1000); settings.setMaxOutputCells(2000); settings.setMaxOutputCharacters(5_000_000);
        var filterIds = jdbc.queryForList("SELECT dimension_filter FROM bi_ind WHERE id=9301",Integer.class);
        jdbc.update("DELETE FROM bi_ind WHERE id=9301");
        filterIds.stream().filter(java.util.Objects::nonNull).forEach(id -> jdbc.update("DELETE FROM bi_dimension_filter WHERE id=?",id));
        if (connectionId != null) connections.deleteById(connectionId);
        jdbc.update("DELETE FROM bi_user WHERE id=9301");
        jdbc.update("DELETE FROM report_sales");
    }
    FieldDTO field(int id,String name,String kind,String type) {
        FieldDTO field = new FieldDTO(); field.setFieldId(id); field.setName(name); field.setTitle(name); field.setNickname(name);
        field.setTableNickname("s"); field.setFieldType(kind); field.setDataType(type); field.setDefaultField("S");
        field.setAggregationType(kind.equals("M") ? "SUM" : "EMPTY"); field.setVisualizationSequence(id);
        field.setOrder(id); field.setDisplayLocation(1); field.setColumnAlignment("D"); field.setColumnWidth(100);
        field.setVerticalAnalysisType("N"); field.setHorizontalAnalysisType("N"); field.setDateMask(""); field.setNumDecimalPositions(2);
        return field;
    }
    IndicatorDTO report() {
        IndicatorDTO report = new IndicatorDTO(); report.setCode(9301); report.setName("Reporting fixture");
        report.setTenantId(connectionId); report.setCompanyId(1); report.setAreaCode(1); report.setTableType(1);
        report.setFromClause("FROM report_sales s"); report.setWhereClause("WHERE 1=1");
        report.setFields(new ArrayList<>(List.of(field(1,"name","D","S"),field(2,"amount","M","N"),field(3,"day","D","D"))));
        return report;
    }
    void filter(IndicatorDTO report,String value) {
        ConditionDTO condition = new ConditionDTO(); condition.setField(report.getFields().get(0));
        OperatorDTO operator = new OperatorDTO(); operator.setSymbol("="); condition.setOperator(operator);
        condition.setParameterValues(List.of(value));
        DimensionFilterDTO filter = new DimensionFilterDTO(); filter.setCondition(condition);
        report.getFilters().setDimensionFilter(filter);
    }
    String execute(IndicatorDTO report,int expected) throws Exception {
        return http.perform(post("/api/v1/analysis/9301/table").contentType("application/json").content(json.writeValueAsBytes(report)))
                .andExpect(result -> assertEquals(expected,result.getResponse().getStatus(),() -> String.valueOf(result.getResolvedException()))).andReturn().getResponse().getContentAsString();
    }
    @Test void queryFiltersTreatInjectionAndApostrophesAsLiteralValues() throws Exception {
        IndicatorDTO report = report(); filter(report,ATTACK);
        String result = execute(report,200);
        assertFalse(json.readTree(result).has("error"));
        assertTrue(json.readTree(result).path("table").toString().contains("DROP TABLE report_sales"));
        assertFalse(json.readTree(result).path("table").toString().contains("O'Brien"));
        assertEquals(4,jdbc.queryForObject("SELECT COUNT(*) FROM report_sales",Integer.class));
        filter(report,"O'Brien"); result = execute(report,200);
        assertTrue(json.readTree(result).path("table").toString().contains("O'Brien")); assertFalse(json.readTree(result).path("table").toString().contains("A AND B"));
    }
    @Test void savedFilterStringsAndTypedDatesWorkWithRealJdbc() throws Exception {
        IndicatorDTO report = report();
        report.setDimensionFilters("s.name IN ('O''Brien','A AND B') AND s.day >= '2026-01-01'");
        String result = execute(report,200);
        assertTrue(json.readTree(result).path("table").toString().contains("O'Brien")); assertTrue(json.readTree(result).path("table").toString().contains("A AND B")); assertFalse(json.readTree(result).path("table").toString().contains("DROP TABLE report_sales"));
    }
    @Test void rejectsAnOverflowRowRatherThanReturningTruncatedTotals() throws Exception {
        String result = execute(report(),413);
        assertEquals("REPORT_ROW_LIMIT",json.readTree(result).path("code").asText());
        jdbc.update("DELETE FROM report_sales WHERE name='Other'");
        assertTrue(json.readTree(execute(report(),200)).has("table"));
    }
    @Test void rejectsOversizedValuesAndInvalidNumbers() throws Exception {
        jdbc.update("DELETE FROM report_sales"); jdbc.update("INSERT INTO report_sales VALUES (?,1,'2026-01-15')","x".repeat(65));
        assertEquals("REPORT_VALUE_LIMIT",json.readTree(execute(report(),413)).path("code").asText());
        IndicatorDTO report = report(); ConditionDTO condition = new ConditionDTO(); condition.setField(report.getFields().get(1));
        OperatorDTO operator = new OperatorDTO(); operator.setSymbol(">"); condition.setOperator(operator); condition.setValue("0 OR 1=1");
        DimensionFilterDTO filter = new DimensionFilterDTO(); filter.setCondition(condition); report.getFilters().setDimensionFilter(filter);
        execute(report,400);
    }
    @Test void boundsFieldCountBeforeMappingTheEngine() throws Exception {
        IndicatorDTO report = report(); report.setFields(Collections.nCopies(129,report.getFields().get(0)));
        assertEquals("REPORT_FIELD_LIMIT",json.readTree(execute(report,413)).path("code").asText());
    }
    @Test void dimensionMetricAndRenderedOutputLimitsFailExplicitly() throws Exception {
        IndicatorDTO report = report(); filter(report,"O'Brien");
        settings.setMaxDimensions(1);
        assertEquals("REPORT_DIMENSION_LIMIT",json.readTree(execute(report,413)).path("code").asText());
        settings.setMaxDimensions(30); settings.setMaxMetricCells(1);
        assertEquals("REPORT_CELL_LIMIT",json.readTree(execute(report,413)).path("code").asText());
        settings.setMaxMetricCells(1000); settings.setMaxOutputCells(1);
        assertEquals("REPORT_OUTPUT_LIMIT",json.readTree(execute(report,413)).path("code").asText());
        settings.setMaxOutputCells(2000);
        assertTrue(json.readTree(execute(report,200)).has("table"));
    }
    @Test void filtersRoundTripThroughTheExistingSaveApiWithoutLosingLiteralData() throws Exception {
        jdbc.update("UPDATE report_sales SET name=? WHERE name='Other'","path\\name, O'Brien AND sons");
        IndicatorDTO report = report(); filter(report,"path\\name, O'Brien AND sons");
        http.perform(post("/api/v1/filters/9301/update").contentType("application/json").content(json.writeValueAsBytes(report.getFilters())))
                .andExpect(status().isOk());
        String stored = http.perform(get("/api/v1/analysis/9301")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        report.setFilters(new FiltersDTO()); report.setDimensionFilters(json.readTree(stored).path("dimensionFilters").asText());
        String table = json.readTree(execute(report,200)).path("table").toString();
        assertTrue(table.contains("O'Brien AND sons")); assertFalse(table.contains("A AND B"));
    }
    @Test void typedMetricWhereAndHavingFiltersWorkTogether() throws Exception {
        IndicatorDTO report = report();
        report.setDimensionFilters("s.name IN ('O''Brien','A AND B') AND s.day >= '2026-01-01'");
        report.setMetricSqlFilters("HAVING SUM(s.amount) >= 10.25");
        report.setMetricFilters("HAVING SUM(s.amount) >= 12.50 AND SUM(s.amount) < 13");
        String table = json.readTree(execute(report,200)).path("table").toString();
        assertTrue(table.contains("O'Brien")); assertTrue(table.contains("A AND B")); assertFalse(table.contains("DROP TABLE report_sales"));
    }
    @Test void filterBuilderRejectsInvalidInputAndKeepsSuccessfulResponseShape() throws Exception {
        http.perform(post("/api/v1/filters/build").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("Invalid request"));
        var input = new com.msoft.mbi.data.api.data.inputs.FilterBuilderInput();
        input.setFilters(new FiltersDTO());
        input.setField(field(1, "name", "D", "S"));
        input.setOperator("="); input.setValue("O'Brien"); input.setLink("0"); input.setConnector("AND");
        http.perform(post("/api/v1/filters/build").contentType("application/json").content(json.writeValueAsBytes(input)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dimensionFilter.condition.value").value("O'Brien"));
    }

    @Test void savingOversizedFiltersFailsBeforeChangingStoredFilters() throws Exception {
        ConditionDTO condition = new ConditionDTO();
        condition.setField(field(1, "name", "D", "S"));
        condition.setParameterValues(Collections.nCopies(2001, "x"));
        DimensionFilterDTO dimension = new DimensionFilterDTO(); dimension.setCondition(condition);
        FiltersDTO filters = new FiltersDTO(); filters.setDimensionFilter(dimension);
        http.perform(post("/api/v1/filters/9301/update").contentType("application/json").content(json.writeValueAsBytes(filters)))
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("REPORT_PARAMETER_LIMIT"));
        assertNull(jdbc.queryForObject("SELECT dimension_filter FROM bi_ind WHERE id=9301", Integer.class));
    }
}

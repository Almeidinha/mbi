package com.msoft.mbi;

import com.msoft.mbi.data.repositories.*;
import com.msoft.mbi.data.services.CatalogService;
import com.msoft.mbi.model.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "MBI_INTEGRATION_TEST", matches = "true")
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@WithMockUser(username = "catalog-admin@test.invalid", authorities = "ADMIN")
class CatalogConcurrencyIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired BITenantRepository connections;
    @Autowired BIIndRepository indicators;
    @Autowired BIAnalysisFieldRepository fields;
    @Autowired CatalogService catalogs;
    @Autowired EntityManagerFactory factory;
    UUID ownConnection;
    UUID foreignConnection;
    int fixtureFieldId;

    @BeforeEach void fixtures() {
        jdbc.update("INSERT INTO bi_company(id,name,is_active) VALUES (9601,'Catalog A',true),(9701,'Catalog B',true)");
        jdbc.update("INSERT INTO bi_user_group(id,name,role_code) VALUES (9601,'Admin','ADMIN'),(9602,'Reader','USER'),(9701,'Foreign','ADMIN')");
        jdbc.update("INSERT INTO user_group_company(user_group_id,company_id) VALUES (9601,9601),(9602,9601),(9701,9701)");
        jdbc.update("INSERT INTO bi_user(id,email,first_name,password,is_active,user_group_id,company_id) VALUES (9601,'catalog-admin@test.invalid','Admin','unused',true,9601,9601),(9602,'catalog-reader@test.invalid','Reader','unused',true,9602,9601),(9701,'catalog-foreign@test.invalid','Other','unused',true,9701,9701)");
        ownConnection = connection(9601); foreignConnection = connection(9701);
        for (int i = 9601; i <= 9612; i++) {
            jdbc.update("INSERT INTO bi_area(id,company_id,description) VALUES (?,9601,?)", i, "Area " + i);
            indicator(i, 9601, ownConnection, i);
            jdbc.update("INSERT INTO bi_user_indicator(user_id,indicator_id,can_change,is_favorite) VALUES (9601,?,true,false)", i);
        }
        jdbc.update("INSERT INTO bi_area(id,company_id,description) VALUES (9701,9701,'Foreign area')");
        indicator(9701, 9701, foreignConnection, 9701);
        jdbc.update("INSERT INTO bi_user_indicator(user_id,indicator_id,can_change,is_favorite) VALUES (9602,9601,false,false),(9602,9603,false,false)");
        jdbc.update("INSERT INTO bi_user_group_indicator(user_group_id,indicator_id,can_edit) VALUES (9602,9603,false)");
        BIAnalysisFieldEntity field = new BIAnalysisFieldEntity();
        field.setId(BiAnalysisFieldId.builder().indicatorId(9601).fieldId(1).build());
        field.setIndicator(indicators.findById(9601).orElseThrow());
        field.setName("amount"); field.setTitle("Amount"); field.setDataType("N"); field.setFieldType("M"); field.setDecimalPositions(2);
        field.setFieldTotalization("N"); field.setVertical("N"); field.setHorizontal("N");
        fixtureFieldId = fields.saveAndFlush(field).getId().getFieldId();
    }

    private UUID connection(int company) {
        BITenantEntity connection = new BITenantEntity();
        connection.setCompanyId(company); connection.setConnectionName("Catalog reporting"); connection.setDatabaseTypeValue(0);
        connection.setHost("localhost"); connection.setPort(3306);
        connection.setDateFormat("yyyy-MM-dd"); connection.setDecimalSeparator(".");
        connection.setUrl("jdbc:mysql://localhost:3306/reporting"); connection.setUsername("reader"); connection.setPassword("test-reporting-secret");
        return connections.saveAndFlush(connection).getId();
    }
    private void indicator(int id, int company, UUID connection, int area) {
        byte[] binary = java.nio.ByteBuffer.allocate(16).putLong(connection.getMostSignificantBits()).putLong(connection.getLeastSignificantBits()).array();
        jdbc.update("INSERT INTO bi_ind(id,name,company_id,connection_id,area_id,table_type,scheduled,default_graph,last_updated_user,is_frozen,uses_sequence,inherits_fields,inherits_restriction) VALUES (?,?,?,?,?,1,false,0,0,false,false,false,false)", id, "Catalog " + id, company, binary, area);
    }
    @AfterEach void cleanup() {
        var dimensionIds = jdbc.queryForList("SELECT dimension_filter FROM bi_ind WHERE company_id IN (9601,9701)", Integer.class);
        jdbc.update("DELETE FROM bi_analysis_field WHERE indicator_id BETWEEN 9601 AND 9701");
        jdbc.update("DELETE FROM bi_user_indicator WHERE indicator_id BETWEEN 9601 AND 9701");
        jdbc.update("DELETE FROM bi_user_group_indicator WHERE indicator_id BETWEEN 9601 AND 9701");
        jdbc.update("DELETE FROM bi_ind WHERE company_id IN (9601,9701)");
        dimensionIds.stream().filter(Objects::nonNull).forEach(id -> jdbc.update("DELETE FROM bi_dimension_filter WHERE id=?", id));
        if (ownConnection != null) connections.deleteById(ownConnection);
        if (foreignConnection != null) connections.deleteById(foreignConnection);
        jdbc.update("DELETE FROM bi_area WHERE company_id IN (9601,9701)");
        jdbc.update("DELETE FROM bi_user WHERE company_id IN (9601,9701)");
        jdbc.update("DELETE FROM user_group_company WHERE company_id IN (9601,9701)");
        jdbc.update("DELETE FROM bi_user_group WHERE id IN (9601,9602,9701)");
        jdbc.update("DELETE FROM bi_company WHERE id IN (9601,9701)");
    }

    @Test void pagesAreStableScopedAndLeaveLegacyArraysIntact() throws Exception {
        http.perform(get("/api/v1/indicator/page?page=1&size=5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].id").value(9606)).andExpect(jsonPath("$.totalElements").value(12))
                .andExpect(jsonPath("$.totalPages").value(3)).andExpect(jsonPath("$.first").value(false));
        http.perform(get("/api/v1/indicator/page?page=10&size=5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(0))).andExpect(jsonPath("$.totalElements").value(12));
        http.perform(get("/api/v1/indicator/list")).andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(12)));
    }

    @Test @WithMockUser(username = "catalog-reader@test.invalid", authorities = "USER")
    void paginationCountsOnlyGrantedIndicatorsAndNeverDuplicatesOverlappingGrants() throws Exception {
        http.perform(get("/api/v1/indicator/page?size=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.content[0].id").value(9601));
        http.perform(get("/api/v1/indicator/page?page=1&size=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(9603));
        http.perform(get("/api/v1/connection/page")).andExpect(status().isForbidden());
    }

    @Test void allCatalogPagesStayWithinTheCompanyAndHideSecrets() throws Exception {
        for (String path : List.of("user", "group", "area", "connection"))
            http.perform(get("/api/v1/" + path + "/page?size=100"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].password").doesNotExist());
        http.perform(get("/api/v1/user/page")).andExpect(jsonPath("$.totalElements").value(2));
        http.perform(get("/api/v1/group/page")).andExpect(jsonPath("$.totalElements").value(2));
        http.perform(get("/api/v1/area/page")).andExpect(jsonPath("$.totalElements").value(12));
        http.perform(get("/api/v1/connection/page")).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test void invalidAndOverflowingPageRequestsFailAsBadRequests() throws Exception {
        for (String query : List.of("page=-1", "size=0", "size=101", "page=2147483647&size=100", "page=invalid"))
            http.perform(get("/api/v1/indicator/page?" + query)).andExpect(status().isBadRequest());
    }

    @Test void staleAreaUpdatesConflictAndLegacyVersionlessUpdatesRemainSupported() throws Exception {
        http.perform(put("/api/v1/area/9601").contentType("application/json").content("{\"description\":\"Winner\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        http.perform(put("/api/v1/area/9601").contentType("application/json").content("{\"description\":\"Stale\",\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
        assertEquals("Winner", jdbc.queryForObject("SELECT description FROM bi_area WHERE id=9601", String.class));
        http.perform(put("/api/v1/area/9601").contentType("application/json").content("{\"description\":\"Legacy\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
    }

    @Test void userGroupAndConnectionUpdatesReturnFreshVersionsAndRejectStaleVersions() throws Exception {
        for (String path : List.of("/api/v1/user/9602", "/api/v1/group/9602", "/api/v1/connection/" + ownConnection)) {
            String body = path.contains("/group/") ? "{\"name\":\"Reader\",\"roleCode\":\"USER\",\"description\":\"Updated\",\"version\":0}"
                    : path.contains("/connection/") ? "{\"connectionName\":\"Updated\",\"version\":0}"
                    : "{\"firstName\":\"Updated\",\"version\":0}";
            var request = path.contains("/group/") ? put(path) : patch(path);
            http.perform(request.contentType("application/json").content(body))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
            request = path.contains("/group/") ? put(path) : patch(path);
            http.perform(request.contentType("application/json").content(body))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
        }
    }

    @Test void analysisAndChildEditsInvalidateTheAggregateVersion() throws Exception {
        http.perform(put("/api/v1/analysis/9601").contentType("application/json").content("{\"tableType\":1,\"fields\":[],\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        http.perform(put("/api/v1/analysis/9601").contentType("application/json").content("{\"tableType\":2,\"version\":0}"))
                .andExpect(status().isConflict());
        String field = json.writeValueAsString(Map.of("id", Map.of("indicatorId", 9601, "fieldId", fixtureFieldId), "version", 0, "title", "Updated metric"));
        http.perform(put("/api/v1/field").contentType("application/json").content(field))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        http.perform(put("/api/v1/field").contentType("application/json").content(field)).andExpect(status().isConflict());
        assertEquals(2L, jdbc.queryForObject("SELECT row_version FROM bi_ind WHERE id=9601", Long.class));
    }

    @Test void filterUpdatesRejectStaleAggregateVersions() throws Exception {
        http.perform(post("/api/v1/filters/9601/update").contentType("application/json").content("{\"version\":0}"))
                .andExpect(status().isOk());
        http.perform(post("/api/v1/filters/9601/update").contentType("application/json").content("{\"version\":0}"))
                .andExpect(status().isConflict());
    }

    @Test void newResourcesRejectCallerAssignedVersions() throws Exception {
        http.perform(post("/api/v1/area").contentType("application/json").content("{\"description\":\"New\",\"version\":0}"))
                .andExpect(status().isBadRequest());
        http.perform(post("/api/v1/field").contentType("application/json").content("{\"id\":{\"indicatorId\":9601,\"fieldId\":9999},\"version\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test void aStaleFieldInABatchRollsBackEarlierChangesAndParentRevision() throws Exception {
        String batch = json.writeValueAsString(List.of(
                Map.of("id", Map.of("indicatorId", 9601, "fieldId", fixtureFieldId), "version", 0, "title", "First edit"),
                Map.of("id", Map.of("indicatorId", 9601, "fieldId", fixtureFieldId), "version", 0, "title", "Stale edit")));
        http.perform(put("/api/v1/field/list").contentType("application/json").content(batch))
                .andExpect(status().isConflict());
        assertEquals("Amount", jdbc.queryForObject("SELECT title FROM bi_analysis_field WHERE indicator_id=9601 AND field_id=?", String.class, fixtureFieldId));
        assertEquals(0L, jdbc.queryForObject("SELECT row_version FROM bi_ind WHERE id=9601", Long.class));
    }

    @Test void overlappingDatabaseTransactionsCannotSilentlyOverwriteEachOther() {
        EntityManager first = factory.createEntityManager();
        EntityManager second = factory.createEntityManager();
        try {
            first.getTransaction().begin(); second.getTransaction().begin();
            BIAreaEntity winner = first.find(BIAreaEntity.class, 9601);
            BIAreaEntity stale = second.find(BIAreaEntity.class, 9601);
            winner.setDescription("Committed winner"); first.getTransaction().commit();
            stale.setDescription("Lost update");
            RuntimeException failure = assertThrows(RuntimeException.class, () -> second.getTransaction().commit());
            Throwable cause = failure;
            while (cause != null && !(cause instanceof OptimisticLockException)) cause = cause.getCause();
            assertNotNull(cause, "The second transaction must fail specifically because of optimistic locking");
            assertEquals("Committed winner", jdbc.queryForObject("SELECT description FROM bi_area WHERE id=9601", String.class));
        } finally {
            if (first.getTransaction().isActive()) first.getTransaction().rollback();
            if (second.getTransaction().isActive()) second.getTransaction().rollback();
            first.close(); second.close();
        }
    }

    @Test void indicatorPageQueriesStayBoundedAndSerializationDoesNotQueryTheDatabase() throws Exception {
        var statistics = factory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        statistics.clear();
        var page = catalogs.indicators(0, 12);
        long queries = statistics.getPrepareStatementCount();
        assertEquals(12, page.content().size());
        assertTrue(queries <= 12, "Expected batched grant loads and joined area/company reads, got " + queries);
        json.writeValueAsBytes(page);
        assertEquals(queries, statistics.getPrepareStatementCount(), "Serialization must not perform lazy SQL");
        http.perform(get("/api/v1/indicator/summary/list")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].biUserIndicators[0].userId").value(9601));
        http.perform(get("/api/v1/user/summary/email?email=catalog-admin@test.invalid"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.biUserGroupByUserGroup.roleCode").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.roleCode").doesNotExist());
    }
}

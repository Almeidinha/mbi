package com.msoft.mbi;

import com.msoft.mbi.data.services.JwtService;
import com.msoft.mbi.data.repositories.BITenantRepository;
import com.msoft.mbi.model.BITenantEntity;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "MBI_INTEGRATION_TEST", matches = "true")
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class SecurityIntegrationTest {
    @Autowired MockMvc http;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtService tokens;
    @Autowired BITenantRepository connections;
    @Autowired com.msoft.mbi.data.services.AnalysisService analyses;
    @Autowired com.msoft.mbi.model.security.ConnectionSecretConverter secrets;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    com.msoft.mbi.data.services.BIUserIndService userPermissions;
    UUID ownConnection;
    UUID foreignConnection;
    String originalHash;

    @BeforeEach void fixtures() {
        jdbc.update("INSERT INTO bi_company (id,name,is_active) VALUES (9001,'Company A',true),(9002,'Company B',true)");
        jdbc.update("INSERT INTO bi_user_group (id,name,role_code) VALUES (9001,'Admin A','ADMIN'),(9002,'Reader A','USER'),(9003,'Admin B','ADMIN')");
        jdbc.update("INSERT INTO user_group_company (user_group_id,company_id) VALUES (9001,9001),(9002,9001),(9003,9002)");
        originalHash = passwords.encode("integration-password");
        for (int id = 9101; id <= 9104; id++) {
            String email = switch(id) { case 9101 -> "admin@test.invalid"; case 9102 -> "reader@test.invalid"; case 9103 -> "other@test.invalid"; default -> "disabled@test.invalid"; };
            int group = id == 9103 ? 9003 : id == 9101 ? 9001 : 9002;
            jdbc.update("INSERT INTO bi_user (id,email,first_name,password,is_active,user_group_id,company_id) VALUES (?,?,?,?,?,?,?)",
                    id,email,"Test",originalHash,id != 9104,group,id == 9103 ? 9002 : 9001);
        }
        ownConnection = connection(9001);
        foreignConnection = connection(9002);
        jdbc.update("INSERT INTO bi_area (id,company_id,description) VALUES (9001,9001,'Area A'),(9002,9002,'Area B')");
        indicator(9201,9001,ownConnection,9001);
        indicator(9202,9001,ownConnection,9001);
        indicator(9203,9002,foreignConnection,9002);
        jdbc.update("INSERT INTO bi_user_indicator (user_id,indicator_id,can_change,is_favorite) VALUES (9102,9201,false,false)");
    }

    private UUID connection(int company) {
        BITenantEntity entity = new BITenantEntity();
        entity.setConnectionName("Reporting "+company); entity.setCompanyId(company); entity.setDatabaseTypeValue(0);
        entity.setUrl("jdbc:mysql://localhost:3306/reporting"); entity.setHost("localhost"); entity.setPort(3306);
        entity.setUsername("reporter"); entity.setPassword("reporting-secret"); entity.setDateFormat("yyyy-MM-dd"); entity.setDecimalSeparator(".");
        return connections.saveAndFlush(entity).getId();
    }

    private void indicator(int id,int company,UUID connection,int area) {
        byte[] uuid = java.nio.ByteBuffer.allocate(16).putLong(connection.getMostSignificantBits()).putLong(connection.getLeastSignificantBits()).array();
        jdbc.update("INSERT INTO bi_ind (id,name,company_id,connection_id,area_id,table_type,scheduled,default_graph,last_updated_user,is_frozen,uses_sequence,inherits_fields,inherits_restriction) VALUES (?,?,?,?,?,1,false,0,0,false,false,false,false)",
                id,"Indicator "+id,company,uuid,area);
    }

    @Test void anonymousMalformedAndDisabledTokensReturn401() throws Exception {
        http.perform(get("/api/v1/indicator/list")).andExpect(status().isUnauthorized());
        http.perform(get("/api/v1/indicator/list").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
        String token = tokens.generateToken(User.withUsername("disabled@test.invalid").password("unused").authorities("USER").disabled(true).build());
        http.perform(get("/api/v1/indicator/list").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
    }

    @Test void signInPreservesSuccessEnvelopeAndHidesFailureDetails() throws Exception {
        http.perform(post("/api/v1/auth/signin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@test.invalid\",\"password\":\"integration-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.authToken",not(emptyOrNullString())))
                .andExpect(jsonPath("$.email").value("admin@test.invalid"));
        http.perform(post("/api/v1/auth/signin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"missing@test.invalid\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("Invalid email or password."));
        assertFalse(jdbc.queryForObject("SELECT is_active FROM bi_user WHERE id=1",Boolean.class));
    }

    @Test @WithMockUser(username="reader@test.invalid",authorities="USER")
    void readerSeesOnlyGrantedIndicatorsAndCannotEscalate() throws Exception {
        http.perform(get("/api/v1/indicator/list")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content",hasSize(1))).andExpect(jsonPath("$.content[0].id").value(9201));
        http.perform(get("/api/v1/analysis/9202")).andExpect(status().isForbidden());
        http.perform(get("/api/v1/analysis/9203")).andExpect(status().isForbidden());
        http.perform(get("/api/v1/indicator/9201/sequence/true")).andExpect(status().isForbidden());
        http.perform(post("/api/v1/user-ind/toggle-can-change/9102/9201")).andExpect(status().isForbidden());
        http.perform(post("/api/v1/user-ind/toggle-favorite/9101/9201")).andExpect(status().isForbidden());
        http.perform(post("/api/v1/user-ind/toggle-favorite/9102/9201")).andExpect(status().isOk());
        http.perform(post("/api/v1/analysis/9201/table").contentType(MediaType.APPLICATION_JSON).content("{\"code\":9201}"))
                .andExpect(status().isForbidden());
        http.perform(post("/api/v1/filters/9201/update").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        assertFalse(jdbc.queryForObject("SELECT can_change FROM bi_user_indicator WHERE user_id=9102 AND indicator_id=9201",Boolean.class));
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    void companyAdminCannotReadOrModifyForeignCompanyResources() throws Exception {
        for (String route : new String[]{"/api/v1/connection/"+foreignConnection,"/api/v1/user/9103","/api/v1/group/9003","/api/v1/area/9002","/api/v1/analysis/9203"})
            http.perform(get(route)).andExpect(status().isForbidden());
        http.perform(delete("/api/v1/connection/"+foreignConnection)).andExpect(status().isForbidden());
        http.perform(put("/api/v1/user/9103").contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"hijacked\"}"))
                .andExpect(status().isForbidden());
        http.perform(get("/api/v1/indicator/list")).andExpect(status().isOk()).andExpect(jsonPath("$.content",hasSize(2)));
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    void passwordsAreAbsentFromResponsesAndEncryptedAtRest() throws Exception {
        http.perform(get("/api/v1/connection/list")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content",hasSize(1))).andExpect(jsonPath("$.content[0].password").doesNotExist());
        http.perform(get("/api/v1/user/summary/email").param("email","admin@test.invalid"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
        String stored = jdbc.queryForObject("SELECT password FROM bi_tenants WHERE company_id=9001",String.class);
        assertTrue(stored.startsWith("mbi:v1:"));
        assertEquals("reporting-secret",connections.findById(ownConnection).orElseThrow().getPassword());
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    void userEditsPreserveCompanyAndPasswordAndRejectForeignGroups() throws Exception {
        http.perform(put("/api/v1/user/9102").contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Changed\",\"biCompanyId\":9002}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.biCompanyId").value(9001)).andExpect(jsonPath("$.password").doesNotExist());
        assertEquals(originalHash,jdbc.queryForObject("SELECT password FROM bi_user WHERE id=9102",String.class));
        http.perform(patch("/api/v1/user/9102").contentType(MediaType.APPLICATION_JSON).content("{\"userGroupId\":9003}"))
                .andExpect(status().isForbidden());
        http.perform(post("/api/v1/user").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"new@test.invalid\",\"firstName\":\"New\",\"userGroupId\":9002}"))
                .andExpect(status().isBadRequest());
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    void repositoryExportsDebugEndpointsAndSignupAreClosed() throws Exception {
        http.perform(get("/bITenantEntities")).andExpect(status().isForbidden());
        http.perform(get("/api/v1/test")).andExpect(status().isForbidden());
        http.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username="reader@test.invalid",authorities="USER")
    void corsAllowsOnlyConfiguredOrigins() throws Exception {
        http.perform(get("/api/v1/indicator/list").header("Origin","https://untrusted.invalid"))
                .andExpect(status().isForbidden());
        http.perform(get("/api/v1/indicator/list").header("Origin","http://localhost:3000"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin","http://localhost:3000"));
    }

    @Test
    void openApiContractIsExposedAndPinsCoreRoutes() throws Exception {
        http.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/signin']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/analysis/{id}']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/indicator/list']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/connection/list']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/group/all']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/user/{id}']").exists());
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void analysisCreationRollsBackWhenPermissionPersistenceFails() {
        var input = new com.msoft.mbi.data.api.data.inputs.AnalysisInput();
        input.setName("Rollback analysis"); input.setConnectionId(ownConnection.toString());
        input.setBiAreaByArea(new com.msoft.mbi.data.api.dtos.BIAreaDTO());
        input.getBiAreaByArea().setId(9001);
        input.setBiSearchClause(new com.msoft.mbi.data.api.dtos.indicators.entities.BISearchClauseDTO());
        input.getBiSearchClause().setSqlText("SELECT 1");
        input.setBiFromClause(new com.msoft.mbi.data.api.dtos.indicators.entities.BIFromClauseDTO());
        input.getBiFromClause().setSqlText("FROM sales");
        input.setBiWhereClause(new com.msoft.mbi.data.api.dtos.indicators.entities.BIWhereClauseDTO());
        input.getBiWhereClause().setSqlText("WHERE 1=1");
        input.setFields(java.util.List.of()); input.setPermissions(java.util.List.of());
        int clauseCount = jdbc.queryForObject("SELECT COUNT(*) FROM bi_search_clause",Integer.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("simulated persistence failure"))
                .when(userPermissions).saveAll(org.mockito.ArgumentMatchers.any());
        assertThrows(IllegalStateException.class, () -> analyses.createAnalysis(input, ownConnection.toString()));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM bi_ind WHERE name='Rollback analysis'",Integer.class));
        assertEquals(clauseCount,jdbc.queryForObject("SELECT COUNT(*) FROM bi_search_clause",Integer.class));
    }

    @AfterEach void removeCommittedRollbackFixture(TestInfo info) {
        if (info.getTestMethod().orElseThrow().getName().equals("analysisCreationRollsBackWhenPermissionPersistenceFails")) {
            jdbc.update("DELETE FROM bi_user_indicator WHERE user_id BETWEEN 9101 AND 9104");
            jdbc.update("DELETE FROM bi_ind WHERE company_id IN (9001,9002)");
            jdbc.update("DELETE FROM bi_tenants WHERE company_id IN (9001,9002)");
            jdbc.update("DELETE FROM bi_area WHERE company_id IN (9001,9002)");
            jdbc.update("DELETE FROM bi_user WHERE id BETWEEN 9101 AND 9104");
            jdbc.update("DELETE FROM user_group_company WHERE company_id IN (9001,9002)");
            jdbc.update("DELETE FROM bi_user_group WHERE id BETWEEN 9001 AND 9003");
            jdbc.update("DELETE FROM bi_company WHERE id IN (9001,9002)");
        }
    }

    @Test @WithMockUser(username="admin@test.invalid",authorities="ADMIN")
    void newUsersHaveExplicitHashedPasswordsAndConnectionsRetainOmittedSecrets() throws Exception {
        http.perform(post("/api/v1/user").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"new@test.invalid\",\"firstName\":\"New\",\"userGroupId\":9002,\"password\":\"a-new-test-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
        String hash = jdbc.queryForObject("SELECT password FROM bi_user WHERE email='new@test.invalid'",String.class);
        assertTrue(passwords.matches("a-new-test-password",hash));
        assertNotEquals(originalHash,hash);
        http.perform(patch("/api/v1/connection/"+ownConnection).contentType(MediaType.APPLICATION_JSON)
                .content("{\"connectionName\":\"Renamed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
        assertEquals("reporting-secret",connections.findById(ownConnection).orElseThrow().getPassword());
    }

    @Test void legacySecretsAreMigratedAndBootstrapNeverResetsAnEstablishedAdmin() {
        jdbc.update("UPDATE bi_tenants SET password='legacy-plaintext' WHERE company_id=9001");
        long before = jdbc.queryForObject("SELECT row_version FROM bi_tenants WHERE company_id=9001", Long.class);
        var bootstrap = new com.msoft.mbi.web.config.SecurityBootstrap(jdbc,secrets,passwords,"initial-admin-password");
        bootstrap.run(null);
        String stored = jdbc.queryForObject("SELECT password FROM bi_tenants WHERE company_id=9001",String.class);
        assertTrue(stored.startsWith("mbi:v1:"));
        assertEquals("legacy-plaintext",secrets.convertToEntityAttribute(stored));
        assertEquals(before + 1, jdbc.queryForObject("SELECT row_version FROM bi_tenants WHERE company_id=9001", Long.class));
        String adminHash = jdbc.queryForObject("SELECT password FROM bi_user WHERE id=1",String.class);
        assertTrue(passwords.matches("initial-admin-password",adminHash));
        new com.msoft.mbi.web.config.SecurityBootstrap(jdbc,secrets,passwords,"different-admin-password").run(null);
        assertEquals(adminHash,jdbc.queryForObject("SELECT password FROM bi_user WHERE id=1",String.class));
        assertEquals(before + 1, jdbc.queryForObject("SELECT row_version FROM bi_tenants WHERE company_id=9001", Long.class));
    }
}

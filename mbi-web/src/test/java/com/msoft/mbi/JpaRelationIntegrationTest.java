package com.msoft.mbi;

import com.msoft.mbi.model.*;
import com.msoft.mbi.data.repositories.BITenantRepository;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MBI_INTEGRATION_TEST",matches="true")
@SpringBootTest
@ActiveProfiles("test")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@org.springframework.security.test.context.support.WithMockUser(username="jpa-admin@test.invalid",authorities="ADMIN")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class JpaRelationIntegrationTest {
    @Autowired EntityManagerFactory factory;
    @Autowired JdbcTemplate jdbc;
    @Autowired BITenantRepository connections;
    @Autowired org.springframework.test.web.servlet.MockMvc http;
    @Autowired com.msoft.mbi.data.services.BIAnalysisFieldService fields;
    @PersistenceContext EntityManager entities;
    UUID connectionId;
    int fieldId;
    @BeforeAll void setup() {
        BITenantEntity connection = new BITenantEntity();
        connection.setConnectionName("Audit"); connection.setCompanyId(1); connection.setDatabaseTypeValue(0);
        connection.setUrl("jdbc:mysql://localhost:3306/reporting"); connection.setHost("localhost"); connection.setPort(3306);
        connection.setUsername("unused"); connection.setPassword("audit-only"); connection.setDateFormat("yyyy-MM-dd"); connection.setDecimalSeparator(".");
        connectionId=connections.saveAndFlush(connection).getId();
        byte[] binary=java.nio.ByteBuffer.allocate(16).putLong(connectionId.getMostSignificantBits()).putLong(connectionId.getLeastSignificantBits()).array();
        jdbc.update("INSERT INTO bi_ind(id,name,company_id,connection_id,area_id,table_type,scheduled,default_graph,last_updated_user,is_frozen,uses_sequence,inherits_fields,inherits_restriction) VALUES (9801,'JPA audit',1,?,1,1,false,0,0,false,false,false,false)",binary);
        jdbc.update("INSERT INTO bi_user(id,email,first_name,password,is_active,user_group_id,company_id) VALUES (9801,'jpa-admin@test.invalid','Audit','unused',true,1,1)");
        jdbc.update("INSERT INTO bi_interface(id,name) VALUES (9801,'Audit interface')");
        jdbc.update("INSERT INTO bi_schedule(id,indicator_id) VALUES (9801,9801),(9802,9801)");
        jdbc.update("INSERT INTO bi_analysis_graph(graph_id,indicator_id,is_minimized) VALUES (9801,9801,false)");
        EntityManager em=factory.createEntityManager();
        try {
            em.getTransaction().begin();
            BIAnalysisFieldEntity field=new BIAnalysisFieldEntity();
            field.setId(BiAnalysisFieldId.builder().indicatorId(9801).fieldId(987654).build());
            field.setIndicator(em.getReference(BIIndEntity.class,9801));
            field.setName("amount");field.setTitle("Amount");field.setFieldType("M");field.setDataType("N");
            field.setFieldTotalization("N");field.setVertical("N");field.setHorizontal("N");
            em.persist(field);em.flush();fieldId=field.getId().getFieldId();em.getTransaction().commit();
            assertEquals(987654, fieldId);
        } finally { if(em.getTransaction().isActive())em.getTransaction().rollback();em.close(); }
    }
    @AfterAll void cleanup() {
        jdbc.update("DELETE FROM bi_analysis_field WHERE indicator_id=9801");
        jdbc.update("DELETE FROM bi_analysis_graph WHERE indicator_id=9801");
        jdbc.update("DELETE FROM bi_schedule WHERE indicator_id=9801");
        jdbc.update("DELETE FROM bi_ind WHERE id=9801");
        jdbc.update("DELETE FROM bi_interface WHERE id=9801");
        jdbc.update("DELETE FROM bi_user WHERE id=9801");
        if(connectionId!=null)connections.deleteById(connectionId);
    }
    private void probe(String label, Consumer<EntityManager> operation) {
        EntityManager em = factory.createEntityManager();
        try {
            em.getTransaction().begin();
            assertDoesNotThrow(() -> { operation.accept(em); em.flush(); }, label);
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }
    @Test void metamodelAndProvidedFieldId() {
        assertEquals(81, factory.getMetamodel().getEntities().size());
        assertEquals(987654,fieldId,"Explicit field identifiers must be preserved");
    }
    @Test void interfaceGrantIdentity() {
        probe("interface-grant",em->{var grant=new BIUserInterfaceEntity();grant.setUserId(1);grant.setInterfaceId(9801);grant.setPermissionLevel(1);
            grant.setBiUserByUser(em.getReference(BIUserEntity.class,1));grant.setBiInterfaceByInterface(em.getReference(BIInterfaceEntity.class,9801));em.persist(grant);});
    }
    @Test void commentsIdentity() {
        probe("comment",em->{var comment=new BICommentsEntity();comment.setId(91);comment.setIndicatorId(9801);comment.setUserId(1);comment.setComment("Audit");comment.setBiIndByInd(em.getReference(BIIndEntity.class,9801));em.persist(comment);});
    }
    @Test void colorRangeIdentity() {
        probe("color-range",em->{var color=new BIColorConditionsEntity();color.setIndicatorId(9801);color.setFieldId(fieldId);color.setInitialValue(BigDecimal.ZERO);color.setFinalValue(BigDecimal.TEN);color.setClassDescription("Audit");
            color.setBiIndByInd(em.getReference(BIIndEntity.class,9801));color.setBiAnalysisField(em.getReference(BIAnalysisFieldEntity.class,BiAnalysisFieldId.builder().indicatorId(9801).fieldId(fieldId).build()));em.persist(color);});
    }
    @Test void graphFilterIdentity() {
        probe("graph-filter",em->{var filter=new BIAnalysisGraphMetFilterEntity();filter.setIndicatorId(9801);filter.setGraphId(9801);filter.setSqlText("amount > 0");
            var id=new BIAnalysisGraphPK();id.setIndicatorId(9801);id.setGraphId(9801);filter.setBiAnalysisGraph(em.getReference(BIAnalysisGraphEntity.class,id));em.persist(filter);});
    }
    @Test void duplicatedKeyAssociationOwnership() {
        probe("schedule-grant",em->{var grant=new BIUserScheduleEntity();grant.setScheduleId(9801);grant.setUserId(1);grant.setBiScheduleUserBySchedule(em.getReference(BIScheduleEntity.class,9802));grant.setBiUserByUser(em.getReference(BIUserEntity.class,1));
            em.persist(grant);em.flush();Object stored=em.createNativeQuery("SELECT schedule_id FROM bi_user_schedule WHERE user_id=1 AND schedule_id IN (9801,9802)",Integer.class).getSingleResult();
            assertEquals(9801, stored);});
    }
    @Test void reportingConnectionReferentialIntegrity() {
        EntityManager em=factory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.remove(em.getReference(BITenantEntity.class, connectionId));
            assertThrows(PersistenceException.class, em::flush);
        } finally {
            if(em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
        assertTrue(connections.existsById(connectionId));
    }
    @Test void connectionOwnershipCannotBeBypassedWithDirectSql() {
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE bi_ind SET company_id=2 WHERE id=9801"));
        assertEquals(1, jdbc.queryForObject("SELECT company_id FROM bi_ind WHERE id=9801", Integer.class));
    }
    @Test void referencedConnectionDeletionReturnsConflict() throws Exception {
        http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/connection/"+connectionId))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("CONNECTION_IN_USE"));
    }
    @Test void userWithAnInterfaceRestrictionSerializesAfterTheServiceTransaction() throws Exception {
        jdbc.update("INSERT INTO bi_access_restriction_interface(user_group_id,interface_id,user_id) VALUES (1,9801,9801)");
        try {
            http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/user/9801"))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.accessRestrictionInterface[0].biUserGroupByUserGroup.id").value(1))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.accessRestrictionInterface[0].biUserGroupByUserGroup.roleCode").value("ADMIN"));
        } finally {
            jdbc.update("DELETE FROM bi_access_restriction_interface WHERE user_id=9801 AND interface_id=9801");
        }
    }
    @Test void apiPreservesExplicitFieldIdsAndAllocatesOmittedOrZeroIds() throws Exception {
        String prefix = "{\"name\":\"metric\",\"title\":\"Metric\",\"fieldType\":\"M\",\"dataType\":\"N\",\"fieldTotalization\":\"N\",\"vertical\":\"N\",\"horizontal\":\"N\",";
        http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/field").contentType("application/json")
                        .content(prefix+"\"id\":{\"indicatorId\":9801,\"fieldId\":87654}}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.id.fieldId").value(87654));
        for (String id : new String[]{"",",\"fieldId\":0"}) {
            http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/field").contentType("application/json")
                            .content(prefix+"\"id\":{\"indicatorId\":9801"+id+"}}"))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.id.fieldId").value(org.hamcrest.Matchers.greaterThan(987654)));
        }
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM bi_analysis_field WHERE indicator_id=9801", Integer.class));
    }
    @Test void transientGrantEquality() {
        var first=BIUserIndEntity.builder().userId(1).indicatorId(9801).build();
        var same=BIUserIndEntity.builder().userId(1).indicatorId(9801).build();
        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        var group=BIUserGroupIndEntity.builder().userGroupId(1).indicatorId(9801).build();
        var sameGroup=BIUserGroupIndEntity.builder().userGroupId(1).indicatorId(9801).build();
        assertEquals(group, sameGroup);
        assertEquals(group.hashCode(), sameGroup.hashCode());
        assertNotEquals(first, new BIUserIndEntity());
    }

    private BIAnalysisFieldEntity newField(Integer id, String name) {
        var field = new BIAnalysisFieldEntity();
        field.setId(BiAnalysisFieldId.builder().indicatorId(9801).fieldId(id).build());
        field.setName(name);
        field.setFieldTotalization("N"); field.setVertical("N"); field.setHorizontal("N");
        return field;
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void bulkFieldsAllocateMissingIdsWithoutOverwritingExplicitBatchIds() {
        int reserved = jdbc.queryForObject("SELECT MAX(field_id)+1 FROM bi_analysis_field WHERE indicator_id=9801", Integer.class);
        var automatic = newField(null, "automatic");
        var explicit = newField(reserved, "explicit");
        var zero = newField(0, "zero");
        var saved = fields.saveAll(java.util.List.of(automatic, explicit, zero));
        entities.flush(); entities.clear();
        assertEquals(java.util.List.of("automatic", "explicit", "zero"), saved.stream().map(BIAnalysisFieldEntity::getName).toList());
        assertEquals(reserved, saved.get(1).getId().getFieldId());
        assertNotEquals(reserved, saved.get(0).getId().getFieldId());
        assertNotEquals(0, saved.get(2).getId().getFieldId());
        assertEquals(3, saved.stream().map(BIAnalysisFieldEntity::getId).distinct().count());
        for (var field : saved) {
            var reloaded = entities.find(BIAnalysisFieldEntity.class, field.getId());
            assertEquals(field.getName(), reloaded.getName());
            assertEquals(9801, reloaded.getIndicator().getId());
        }
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void zeroSentinelDoesNotOverwriteALegacyZeroField() {
        var legacy = newField(0, "legacy zero");
        legacy.setIndicator(entities.getReference(BIIndEntity.class, 9801));
        entities.persist(legacy); entities.flush();
        var saved = fields.save(newField(0, "new field"));
        assertNotEquals(0, saved.getId().getFieldId());
        entities.flush(); entities.clear();
        assertEquals("legacy zero", entities.find(BIAnalysisFieldEntity.class,
                BiAnalysisFieldId.builder().indicatorId(9801).fieldId(0).build()).getName());
    }

    @Test void invalidBulkFieldRollsBackEarlierWritesAndParentRevision() {
        int count = jdbc.queryForObject("SELECT COUNT(*) FROM bi_analysis_field WHERE indicator_id=9801", Integer.class);
        long version = jdbc.queryForObject("SELECT row_version FROM bi_ind WHERE id=9801", Long.class);
        int reserved = jdbc.queryForObject("SELECT MAX(field_id)+1 FROM bi_analysis_field WHERE indicator_id=9801", Integer.class);
        var valid = newField(reserved, "must roll back");
        var invalid = newField(reserved + 1, "invalid parent");
        invalid.getId().setIndicatorId(null);
        assertThrows(IllegalArgumentException.class, () -> fields.saveAll(java.util.List.of(valid, invalid)));
        assertEquals(count, jdbc.queryForObject("SELECT COUNT(*) FROM bi_analysis_field WHERE indicator_id=9801", Integer.class));
        assertEquals(version, jdbc.queryForObject("SELECT row_version FROM bi_ind WHERE id=9801", Long.class));
    }
}

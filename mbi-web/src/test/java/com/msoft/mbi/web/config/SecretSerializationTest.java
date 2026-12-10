package com.msoft.mbi.web.config;
import tools.jackson.databind.ObjectMapper;
import com.msoft.mbi.model.*;
import com.msoft.mbi.model.security.ConnectionSecretConverter;
import com.msoft.mbi.data.api.dtos.user.BIUserDTO;
import com.msoft.mbi.data.api.dtos.user.BIUserSummary;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SecretSerializationTest {
    ObjectMapper json = tools.jackson.databind.json.JsonMapper.builder()
            .disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).build();
    @Test void connectionPasswordIsAcceptedButNeverReturnedOrLogged() throws Exception {
        BITenantEntity entity = json.readValue("{\"password\":\"sensitive\",\"databaseTypeValue\":0}", BITenantEntity.class);
        assertEquals("sensitive", entity.getPassword());
        assertFalse(json.writeValueAsString(entity).contains("sensitive"));
        assertFalse(entity.toString().contains("sensitive"));
    }
    @Test void userEntityDtoAndAuthenticationProjectionDoNotSerializePasswords() throws Exception {
        BIUserEntity entity = new BIUserEntity(); entity.setPassword("hash");
        BIUserDTO dto = new BIUserDTO(); dto.setPassword("plaintext");
        BIUserSummary summary = mock(BIUserSummary.class); when(summary.getPassword()).thenReturn("hash");
        assertFalse(json.readTree(json.writeValueAsString(entity)).has("password"));
        assertFalse(json.readTree(json.writeValueAsString(dto)).has("password"));
        // Serialize by the declared projection contract, as Spring Data does for its proxies.
        assertFalse(json.readTree(json.writerFor(BIUserSummary.class).writeValueAsString(summary)).has("password"));
    }
    @Test void indicatorRequestsCannotDeserializeTheInternalEngineGraph() throws Exception {
        var dto = json.readValue("{\"code\":1,\"partialTotalizations\":{}}", com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO.class);
        assertEquals(1, dto.getCode());
    }
    @Test void credentialsAreEncryptedWithUniqueNoncesAndTamperingIsRejected() {
        String key = java.util.Base64.getEncoder().encodeToString(new byte[32]);
        var converter = new ConnectionSecretConverter(key);
        String first = converter.convertToDatabaseColumn("sensitive");
        assertNotEquals(first, converter.convertToDatabaseColumn("sensitive"));
        assertFalse(first.contains("sensitive"));
        assertEquals("sensitive", converter.convertToEntityAttribute(first));
        byte[] changed = new byte[32]; changed[0] = 1;
        var wrongKey = new ConnectionSecretConverter(java.util.Base64.getEncoder().encodeToString(changed));
        var finalWrongKey = wrongKey;
        assertThrows(IllegalStateException.class, () -> finalWrongKey.convertToEntityAttribute(first));
    }
}

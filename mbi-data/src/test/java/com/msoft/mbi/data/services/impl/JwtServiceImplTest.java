package com.msoft.mbi.data.services.impl;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class JwtServiceImplTest {
    @Test void verifiesSignatureExpiryAndAccountState() {
        byte[] key = new byte[32]; new java.security.SecureRandom().nextBytes(key);
        JwtServiceImpl service = new JwtServiceImpl();
        ReflectionTestUtils.setField(service,"jwtSigningKey", Base64.getEncoder().encodeToString(key));
        var enabled = User.withUsername("user@test.invalid").password("unused").authorities("USER").build();
        String token = service.generateToken(enabled);
        assertTrue(service.isTokenValid(token,enabled));
        assertFalse(service.isTokenValid(token,User.withUserDetails(enabled).disabled(true).build()));
        assertFalse(service.isTokenValid(token,User.withUserDetails(enabled).username("other@test.invalid").build()));
        String expired = Jwts.builder().setSubject(enabled.getUsername()).setExpiration(new Date(0))
                .signWith(Keys.hmacShaKeyFor(key)).compact();
        assertThrows(ExpiredJwtException.class, () -> service.isTokenValid(expired,enabled));
        byte[] wrongKey = key.clone(); wrongKey[0] ^= 1;
        String forged = Jwts.builder().setSubject(enabled.getUsername()).signWith(Keys.hmacShaKeyFor(wrongKey)).compact();
        assertThrows(io.jsonwebtoken.security.SignatureException.class, () -> service.isTokenValid(forged,enabled));
    }
}

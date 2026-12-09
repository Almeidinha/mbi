package com.msoft.mbi.web.config;
import com.msoft.mbi.data.services.*;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class JWTAuthenticationFilterTest {
    UserService users = mock(UserService.class);
    JwtService tokens = mock(JwtService.class);
    JWTAuthenticationFilter filter = new JWTAuthenticationFilter(users, tokens);
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }
    @Test void malformedTokenReturns401WithoutCallingTheController() throws Exception {
        var request = new MockHttpServletRequest(); request.addHeader("Authorization", "Bearer bad");
        var response = new MockHttpServletResponse(); var chain = mock(FilterChain.class);
        when(tokens.extractUserName("bad")).thenThrow(new MalformedJwtException("invalid"));
        filter.doFilter(request, response, chain);
        assertEquals(401, response.getStatus()); assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(chain, users);
    }
    @Test void absentTokenContinuesToTheSecurityChain() throws Exception {
        var request = new MockHttpServletRequest(); var response = new MockHttpServletResponse(); var chain = mock(FilterChain.class);
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        verifyNoInteractions(users, tokens);
    }
}

package com.algotrade.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import jakarta.servlet.http.Cookie;

class JwtAuthenticationFilterTest {

    private static final String EMAIL = "trader@example.com";
    private JwtService jwtService;
    private UserDetailsService userDetailsService;
    private JwtAuthenticationFilter filter;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        jwtService = org.mockito.Mockito.mock(JwtService.class);
        userDetailsService = org.mockito.Mockito.mock(UserDetailsService.class);
        filter = new JwtAuthenticationFilter(jwtService, userDetailsService);
        userDetails = User.withUsername(EMAIL)
            .password("encoded-password")
            .authorities("ROLE_USER")
            .build();
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(userDetails);
        when(jwtService.extractUsername("cookie-token")).thenReturn(EMAIL);
        when(jwtService.extractUsername("header-token")).thenReturn(EMAIL);
        when(jwtService.isTokenValid("cookie-token", userDetails)).thenReturn(true);
        when(jwtService.isTokenValid("header-token", userDetails)).thenReturn(true);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesFromJwtCookie() throws Exception {
        MockHttpServletRequest request = request();
        request.setCookies(new Cookie("jwt_token", "cookie-token"));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertAuthenticatedAsExpected();
        verify(jwtService).extractUsername("cookie-token");
        assertEquals(request, chain.getRequest());
    }

    @Test
    void fallsBackToBearerAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = request();
        request.addHeader("Authorization", "Bearer header-token");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertAuthenticatedAsExpected();
        verify(jwtService).extractUsername("header-token");
    }

    @Test
    void jwtCookieTakesPrecedenceOverAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = request();
        request.setCookies(new Cookie("jwt_token", "cookie-token"));
        request.addHeader("Authorization", "Bearer header-token");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        verify(jwtService).extractUsername("cookie-token");
        verify(jwtService, never()).extractUsername("header-token");
    }

    @Test
    void continuesWithoutAuthenticationWhenNoTokenIsProvided() throws Exception {
        MockHttpServletRequest request = request();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
        verify(userDetailsService, never()).loadUserByUsername(EMAIL);
    }

    @Test
    void invalidTokenDoesNotAuthenticateButContinuesFilterChain() throws Exception {
        MockHttpServletRequest request = request();
        request.addHeader("Authorization", "Bearer invalid-token");
        when(jwtService.extractUsername("invalid-token"))
            .thenThrow(new IllegalArgumentException("bad token"));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/auth/me");
        return request;
    }

    private void assertAuthenticatedAsExpected() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertEquals(EMAIL, authentication.getName());
        assertEquals(userDetails, authentication.getPrincipal());
    }
}

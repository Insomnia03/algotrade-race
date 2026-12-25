package com.algotrade.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.algotrade.auth.security.CookieUtil;
import com.algotrade.auth.service.AuthService;

import jakarta.servlet.http.Cookie;

class AuthControllerTest {

    private AuthService authService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
            new AuthController(authService, new CookieUtil())
        ).build();
    }

    @Test
    void authenticateReturnsMessageAndSetsHttpOnlyJwtCookie() throws Exception {
        when(authService.authenticate(org.mockito.ArgumentMatchers.any()))
            .thenReturn("signed-token");

        MvcResult result = mockMvc.perform(post("/api/auth/authenticate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"trader@example.com","password":"correct-password"}
                    """))
            .andExpect(status().isOk())
            .andReturn();

        assertEquals("{\"message\":\"Login successful\"}",
            result.getResponse().getContentAsString());
        Cookie cookie = result.getResponse().getCookie("jwt_token");
        assertEquals("signed-token", cookie.getValue());
        assertEquals("/", cookie.getPath());
        assertEquals(86400, cookie.getMaxAge());
        assertEquals(true, cookie.isHttpOnly());
        verify(authService).authenticate(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void logoutClearsJwtCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isOk())
            .andReturn();

        assertEquals("{\"message\":\"Logout successful\"}",
            result.getResponse().getContentAsString());
        Cookie cookie = result.getResponse().getCookie("jwt_token");
        assertEquals(0, cookie.getMaxAge());
        assertEquals("/", cookie.getPath());
        assertEquals(true, cookie.isHttpOnly());
    }
}

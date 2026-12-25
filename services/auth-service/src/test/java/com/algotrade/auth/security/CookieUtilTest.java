package com.algotrade.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.Cookie;

class CookieUtilTest {

    private final CookieUtil cookieUtil = new CookieUtil();

    @Test
    void createsHttpOnlyCookieWithExpectedLifetimeAndSameSite() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieUtil.createCookie(response, "signed-token", 3600);

        Cookie cookie = response.getCookie("jwt_token");
        assertEquals("signed-token", cookie.getValue());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertEquals("/", cookie.getPath());
        assertEquals(3600, cookie.getMaxAge());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
    }

    @Test
    void clearsJwtCookieImmediately() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieUtil.clearCookie(response);

        Cookie cookie = response.getCookie("jwt_token");
        assertTrue(cookie.isHttpOnly());
        assertEquals("/", cookie.getPath());
        assertEquals(0, cookie.getMaxAge());
    }

    @Test
    void readsJwtCookieAndReturnsNullWhenMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertNull(cookieUtil.getTokenFromCookies(request));

        request.setCookies(new Cookie("jwt_token", "signed-token"));
        assertEquals("signed-token", cookieUtil.getTokenFromCookies(request));
    }
}

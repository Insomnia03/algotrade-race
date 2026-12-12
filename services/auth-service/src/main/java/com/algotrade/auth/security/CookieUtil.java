package com.algotrade.auth.security;

import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;

@Component
public class CookieUtil {

    private static final String JWT_COOKIE_NAME = "jwt_token";

    public void createCookie(HttpServletResponse response , String token , int maxAgeInSeconds) {
        Cookie cookie = new Cookie(JWT_COOKIE_NAME, token);
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeInSeconds);
        // cookie.setAttribute("SameSite", "Strict");
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);

    }

    public void clearCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(JWT_COOKIE_NAME, null);
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    public String getTokenFromCookies(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request , JWT_COOKIE_NAME);
        return (cookie != null) ? cookie.getValue() : null;

    }
    
}

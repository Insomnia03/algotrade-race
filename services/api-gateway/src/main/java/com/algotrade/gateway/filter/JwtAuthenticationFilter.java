package com.algotrade.gateway.filter;

import java.util.Arrays;
import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import com.algotrade.gateway.exception.GlobalExceptionHandler;
import com.algotrade.gateway.security.JwtTokenValidator;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Slf4j 
@Component 
public class JwtAuthenticationFilter extends AbstractGatewayFilterFactory<JwtAuthenticationFilter.Config>{

    private static final String BEARER_PREFIX = "Bearer ";
    public static final String AUTH_USER_HEADER = "X-Auth-User";
    public static final String AUTH_ROLE_HEADER = "X-Auth-Role";

    private final JwtTokenValidator tokenValidator;
    private final GlobalExceptionHandler errorHandler;

    public JwtAuthenticationFilter(JwtTokenValidator tokenValidator , GlobalExceptionHandler errorHandler) {
        super(Config.class);
        this.tokenValidator = tokenValidator;
        this.errorHandler = errorHandler;
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("requiredRoles");
    }

    @Getter
    @Setter
    public static class Config {
        private String requiredRoles;

        public List<String> getAllowedRoles() {
            if (requiredRoles == null || requiredRoles.isBlank()) {
                return List.of();
            }
            return Arrays.stream(requiredRoles.split(","))
                    .map(String::trim)
                    .toList();
        }
    }

    @Override 
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            // String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            // if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            //     return errorHandler.writeError(exchange, HttpStatus.UNAUTHORIZED, "Missing or malformed Authorization header");
            // }
            // String token = authHeader.substring(BEARER_PREFIX.length());
            String token = null;
            if (request.getCookies().containsKey("jwt_token")) {
                token = request.getCookies().getFirst("jwt_token").getValue();
            }
            if ( token == null) {
                String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
                    token = authHeader.substring(BEARER_PREFIX.length());
                }
            }

            if (token == null) {
                return errorHandler.writeError(exchange, HttpStatus.UNAUTHORIZED, "Missing JWT cookie or Authorization header");
            }

            try {
                Claims claims = tokenValidator.validateAndExtractClaims(token);
                String subject = claims.getSubject();
                String role = claims.get("role", String.class);

                if(subject == null || subject.isBlank() || role == null || role.isBlank()) {
                    return errorHandler.writeError(exchange, HttpStatus.UNAUTHORIZED, "Token is missing required identity claims");
                }

                List<String> allowedRoles = config.getAllowedRoles();

                if (!allowedRoles.isEmpty() && !allowedRoles.contains(role)) {
                    log.warn("Access denied for user [{}] with role [{}] on path [{}]" ,
                        subject , role, request.getURI().getPath()
                    );
                    return errorHandler.writeError(exchange, HttpStatus.FORBIDDEN, "Insufficient permissions to access this resource");
                }

                ServerHttpRequest mutatedRequest = request.mutate()
                    .headers(headers ->{
                        headers.remove(AUTH_USER_HEADER);
                        headers.remove(AUTH_ROLE_HEADER);
                        headers.set(AUTH_USER_HEADER, subject);
                        headers.set(AUTH_ROLE_HEADER, role);
                    } )
                    .build();

                    return chain.filter(exchange.mutate().request(mutatedRequest).build());
                
            } catch (ExpiredJwtException ex) {
                log.warn("Rejected expired JWT for path: {}", request.getURI().getPath());
                return errorHandler.writeError(exchange, HttpStatus.UNAUTHORIZED, "JWT token has expired");

            } catch (JwtException | IllegalArgumentException ex) {
                log.warn("Rejected invalid JWT for path: {} - {}" , request.getURI().getPath(),ex.getMessage());
                return errorHandler.writeError(exchange, HttpStatus.UNAUTHORIZED, "Invalid JWT token");

            }

        };
    }
    
}

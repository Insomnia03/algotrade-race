package com.algotrade.gateway.filter;

import java.util.UUID;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@Slf4j 
@Component 
public class CorrelationIdFilter implements GlobalFilter, Ordered{
    
    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";

    @Override 
    public Mono<Void> filter(ServerWebExchange exchange , GatewayFilterChain chain) {
        String correlationId  = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID_HEADER);
        if(correlationId  == null || correlationId.isBlank()) {
            correlationId  = UUID.randomUUID().toString();
        }

        final String finalCorrelationId = correlationId;
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
            .header(CORRELATION_ID_HEADER, finalCorrelationId)
            .build();

        exchange.getResponse().getHeaders().add(CORRELATION_ID_HEADER, finalCorrelationId);

        log.debug("Incoming request [{}] {} {}" ,finalCorrelationId,
            mutatedRequest.getMethod(),mutatedRequest.getURI().getPath()
        );

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
            

    }

    @Override 
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
    
}

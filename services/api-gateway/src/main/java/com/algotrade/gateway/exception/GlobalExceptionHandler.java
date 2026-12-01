package com.algotrade.gateway.exception;


import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import com.algotrade.gateway.filter.CorrelationIdFilter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j 
@Component
@Order(-2)
@RequiredArgsConstructor
public class GlobalExceptionHandler implements ErrorWebExceptionHandler{


    private final ObjectMapper objectMapper;
    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String message = "An Unexpected gateway error occurred";

        if(ex instanceof ResponseStatusException rse) {
            status = HttpStatus.valueOf(rse.getStatusCode().value());
            message = rse.getReason() != null ? rse.getReason() : status.getReasonPhrase();
        } else if (ex instanceof ConnectException || (ex.getCause() instanceof ConnectException )) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
            message = "Downstream service is currently unavailable";
            log.error("Downstream connection refused for path [{}] {}" ,
                exchange.getRequest().getURI().getPath(),ex.getMessage()
            );


        } else {
            log.error("Unhandled gateway exception on path [{}]:",
                exchange.getRequest().getURI().getPath(), ex
            );
        }

        return writeError(exchange, status, message);

    }

    public Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, String message) {

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String correlationId = exchange.getRequest().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);

        Map<String , Object> errorBody = new LinkedHashMap<>();
        errorBody.put("timestamp" , Instant.now().toString());
        errorBody.put("status" , status.value());
        errorBody.put("error" , status.getReasonPhrase());
        errorBody.put("message", message);
        errorBody.put("correlationId" , correlationId);

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(errorBody);
        } catch(JacksonException e) {
            bytes = "{\"error\":\"Internal Gateway Serialization Error\"}".getBytes(StandardCharsets.UTF_8);
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));


    }
    
}

package com.revisia.quiz.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.websocket")
public record WebSocketProperties(List<String> allowedOrigins) {

    public WebSocketProperties {
        if (allowedOrigins == null || allowedOrigins.isEmpty()) {
            throw new IllegalArgumentException("app.websocket.allowed-origins must not be empty");
        }
    }
}

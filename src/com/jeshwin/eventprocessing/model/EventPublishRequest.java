package com.jeshwin.eventprocessing.model;

import java.util.Map;

public record EventPublishRequest(String eventType, String source, String payload, String partitionKey) {
    public static EventPublishRequest fromMap(Map<String, String> payload) {
        return new EventPublishRequest(
                required(payload, "eventType"),
                required(payload, "source"),
                required(payload, "payload"),
                required(payload, "partitionKey"));
    }

    private static String required(Map<String, String> payload, String field) {
        String value = payload.get(field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing field: " + field);
        }
        return value.trim();
    }
}

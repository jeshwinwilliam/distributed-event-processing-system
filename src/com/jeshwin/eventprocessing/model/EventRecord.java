package com.jeshwin.eventprocessing.model;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public record EventRecord(
        String eventId,
        String eventType,
        String source,
        String payload,
        String partitionKey,
        EventStatus status,
        int attemptCount,
        String processorNode,
        String message,
        Instant createdAt,
        Instant updatedAt) {

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("eventId", eventId);
        map.put("eventType", eventType);
        map.put("source", source);
        map.put("payload", payload);
        map.put("partitionKey", partitionKey);
        map.put("status", status.name());
        map.put("attemptCount", attemptCount);
        map.put("processorNode", processorNode);
        map.put("message", message);
        map.put("createdAt", createdAt.toString());
        map.put("updatedAt", updatedAt.toString());
        return map;
    }
}


















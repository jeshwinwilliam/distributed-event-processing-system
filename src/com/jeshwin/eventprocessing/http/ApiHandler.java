package com.jeshwin.eventprocessing.http;

import com.jeshwin.eventprocessing.model.EventPublishRequest;
import com.jeshwin.eventprocessing.service.EventProcessingService;
import com.jeshwin.eventprocessing.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ApiHandler {
    private ApiHandler() {
    }

    public static HttpHandler healthHandler() {
        return exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeError(exchange, 405, "Method not allowed");
                return;
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("status", "UP");
            response.put("service", "distributed-event-processing-system");
            writeJson(exchange, 200, response);
        };
    }

    public static HttpHandler publishHandler(EventProcessingService eventProcessingService) {
        return exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeError(exchange, 405, "Method not allowed");
                return;
            }

            try {
                EventPublishRequest request =
                        EventPublishRequest.fromMap(JsonUtil.parseObject(readRequestBody(exchange)));
                writeJson(exchange, 202, eventProcessingService.publishEvent(request).toMap());
            } catch (IllegalArgumentException exception) {
                writeError(exchange, 400, exception.getMessage());
            }
        };
    }

    public static HttpHandler eventLookupHandler(EventProcessingService eventProcessingService) {
        return exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeError(exchange, 405, "Method not allowed");
                return;
            }

            String path = exchange.getRequestURI().getPath();
            String prefix = "/api/events/";
            if (!path.startsWith(prefix) || path.length() <= prefix.length()) {
                writeError(exchange, 404, "Event ID not provided");
                return;
            }

            try {
                String eventId = path.substring(prefix.length());
                writeJson(exchange, 200, eventProcessingService.findEvent(eventId).toMap());
            } catch (IllegalArgumentException exception) {
                writeError(exchange, 404, exception.getMessage());
            }
        };
    }

    public static HttpHandler deadLetterHandler(EventProcessingService eventProcessingService) {
        return exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeError(exchange, 405, "Method not allowed");
                return;
            }

            writeJson(exchange, 200, eventProcessingService.deadLetterResponse());
        };
    }

    public static HttpHandler metricsHandler(EventProcessingService eventProcessingService) {
        return exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeError(exchange, 405, "Method not allowed");
                return;
            }

            writeJson(exchange, 200, eventProcessingService.metricsResponse());
        };
    }

    private static String readRequestBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void writeError(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        writeJson(exchange, statusCode, payload);
    }

    private static void writeJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] response = JsonUtil.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}

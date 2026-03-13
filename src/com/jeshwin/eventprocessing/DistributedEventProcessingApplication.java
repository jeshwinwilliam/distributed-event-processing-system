package com.jeshwin.eventprocessing;

import com.jeshwin.eventprocessing.http.ApiHandler;
import com.jeshwin.eventprocessing.service.EventProcessingService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public final class DistributedEventProcessingApplication {
    private DistributedEventProcessingApplication() {
    }

    public static void main(String[] args) throws IOException {
        EventProcessingService eventProcessingService = new EventProcessingService();
        eventProcessingService.startWorkers();

        HttpServer server = HttpServer.create(new InetSocketAddress(9090), 0);
        server.createContext("/api/health", ApiHandler.healthHandler());
        server.createContext("/api/events/publish", ApiHandler.publishHandler(eventProcessingService));
        server.createContext("/api/events/dead-letter", ApiHandler.deadLetterHandler(eventProcessingService));
        server.createContext("/api/events", ApiHandler.eventLookupHandler(eventProcessingService));
        server.createContext("/api/metrics", ApiHandler.metricsHandler(eventProcessingService));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("Distributed Event Processing System running on http://localhost:9090");
        System.out.println("Use Ctrl+C to stop the server.");
    }
}

package com.jeshwin.eventprocessing.service;

import com.jeshwin.eventprocessing.model.EventPublishRequest;
import com.jeshwin.eventprocessing.model.EventRecord;
import com.jeshwin.eventprocessing.model.EventStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class EventProcessingService {
    private static final int MAX_RETRIES = 2;

    private final BlockingQueue<EventRecord> queue = new LinkedBlockingQueue<>();
    private final Map<String, EventRecord> events = new ConcurrentHashMap<>();
    private final List<EventRecord> deadLetterEvents = java.util.Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger receivedCount = new AtomicInteger();
    private final AtomicInteger processedCount = new AtomicInteger();
    private final AtomicInteger retryCount = new AtomicInteger();
    private final AtomicInteger deadLetterCount = new AtomicInteger();
    private volatile boolean workersStarted;

    public EventRecord publishEvent(EventPublishRequest request) {
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        EventRecord eventRecord = new EventRecord(
                eventId,
                request.eventType(),
                request.source(),
                request.payload(),
                request.partitionKey(),
                EventStatus.RECEIVED,
                0,
                assignNode(request.partitionKey()),
                "Event accepted for asynchronous processing",
                now,
                now);

        events.put(eventId, eventRecord);
        queue.offer(eventRecord);
        receivedCount.incrementAndGet();
        return eventRecord;
    }

    public EventRecord findEvent(String eventId) {
        EventRecord eventRecord = events.get(eventId);
        if (eventRecord == null) {
            throw new IllegalArgumentException("Event not found");
        }
        return eventRecord;
    }

    public Map<String, Object> deadLetterResponse() {
        List<Map<String, Object>> items = new ArrayList<>();
        synchronized (deadLetterEvents) {
            for (EventRecord eventRecord : deadLetterEvents) {
                items.add(eventRecord.toMap());
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("count", deadLetterEvents.size());
        payload.put("events", items);
        return payload;
    }

    public Map<String, Object> metricsResponse() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("received", receivedCount.get());
        payload.put("processed", processedCount.get());
        payload.put("retried", retryCount.get());
        payload.put("deadLettered", deadLetterCount.get());
        payload.put("queueDepth", queue.size());
        return payload;
    }

    public synchronized void startWorkers() {
        if (workersStarted) {
            return;
        }
        workersStarted = true;

        Thread workerOne = createWorker("node-a");
        Thread workerTwo = createWorker("node-b");
        workerOne.start();
        workerTwo.start();
    }

    private Thread createWorker(String workerName) {
        Thread thread = new Thread(() -> {
            while (true) {
                try {
                    EventRecord eventRecord = queue.take();
                    processEvent(eventRecord, workerName);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, workerName + "-worker");
        thread.setDaemon(true);
        return thread;
    }

    private void processEvent(EventRecord eventRecord, String workerName) {
        EventRecord processingRecord = updateEvent(
                eventRecord, EventStatus.PROCESSING, eventRecord.attemptCount(), workerName, "Worker picked up event");

        if (shouldDeadLetter(processingRecord)) {
            EventRecord deadLetterRecord = updateEvent(
                    processingRecord,
                    EventStatus.DEAD_LETTER,
                    processingRecord.attemptCount() + 1,
                    workerName,
                    "Permanent failure routed to dead-letter queue");
            deadLetterEvents.add(deadLetterRecord);
            deadLetterCount.incrementAndGet();
            return;
        }

        if (shouldRetry(processingRecord) && processingRecord.attemptCount() < MAX_RETRIES) {
            EventRecord retryRecord = updateEvent(
                    processingRecord,
                    EventStatus.RETRYING,
                    processingRecord.attemptCount() + 1,
                    workerName,
                    "Transient failure detected, event re-queued");
            retryCount.incrementAndGet();
            queue.offer(retryRecord);
            return;
        }

        EventRecord processedRecord = updateEvent(
                processingRecord,
                EventStatus.PROCESSED,
                processingRecord.attemptCount() + 1,
                workerName,
                "Event processed successfully");
        processedCount.incrementAndGet();
    }

    private EventRecord updateEvent(
            EventRecord eventRecord, EventStatus status, int attemptCount, String workerName, String message) {
        EventRecord updatedRecord = new EventRecord(
                eventRecord.eventId(),
                eventRecord.eventType(),
                eventRecord.source(),
                eventRecord.payload(),
                eventRecord.partitionKey(),
                status,
                attemptCount,
                workerName,
                message,
                eventRecord.createdAt(),
                Instant.now());
        events.put(updatedRecord.eventId(), updatedRecord);
        return updatedRecord;
    }

    private boolean shouldRetry(EventRecord eventRecord) {
        return eventRecord.payload().contains("simulate_retry=true");
    }

    private boolean shouldDeadLetter(EventRecord eventRecord) {
        return eventRecord.payload().contains("simulate_failure=permanent");
    }

    private String assignNode(String partitionKey) {
        int bucket = Math.abs(partitionKey.hashCode()) % 2;
        return bucket == 0 ? "node-a" : "node-b";
    }
}

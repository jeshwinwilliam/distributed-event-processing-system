package com.jeshwin.eventprocessing.model;

public enum EventStatus {
    RECEIVED,
    PROCESSING,
    PROCESSED,
    RETRYING,
    DEAD_LETTER
}

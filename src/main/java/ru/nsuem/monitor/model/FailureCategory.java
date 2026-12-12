package ru.nsuem.monitor.model;

public enum FailureCategory {
    NONE,
    REPORTED_DOWN,
    TIMEOUT,
    CONNECTION_ERROR,
    HTTP_4XX,
    HTTP_5XX,
    INVALID_RESPONSE,
    UNKNOWN_ERROR
}

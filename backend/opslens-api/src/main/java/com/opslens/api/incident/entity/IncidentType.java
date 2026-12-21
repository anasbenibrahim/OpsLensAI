package com.opslens.api.incident.entity;

public enum IncidentType {
    DOWNTIME,        // connection refused, DNS failure
    TIMEOUT,         // read/connect timeout
    HTTP_ERROR,      // non-2xx response
    SLOW_RESPONSE    // response time above threshold (future)
}
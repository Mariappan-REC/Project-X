package com.projectx.backend.model;

/**
 * Indicates the provenance and freshness of platform statistics.
 */
public enum DataProvenance {
    SAMPLE,
    IMPORTED,
    LIVE,
    STALE,
    UNAVAILABLE,
    NOT_CONFIGURED
}

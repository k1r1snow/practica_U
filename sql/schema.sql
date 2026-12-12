-- =============================================================================
-- Service Availability Monitoring System — PostgreSQL DDL Schema
-- Database: service_monitor (PostgreSQL 15+)
-- =============================================================================

CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(32)  NOT NULL CHECK (role IN ('ROLE_ADMIN', 'ROLE_USER')),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS apps (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(128) NOT NULL UNIQUE,
    health_url  VARCHAR(512) NOT NULL,
    description VARCHAR(500),
    timeout_ms  INTEGER      NOT NULL DEFAULT 5000 CHECK (timeout_ms >= 500 AND timeout_ms <= 60000),
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS health_checks (
    id               BIGSERIAL PRIMARY KEY,
    app_id           BIGINT       NOT NULL REFERENCES apps(id) ON DELETE CASCADE,
    checked_at       TIMESTAMPTZ  NOT NULL,
    status           VARCHAR(32)  NOT NULL CHECK (status IN ('UP', 'DOWN', 'OUT_OF_SERVICE', 'UNKNOWN')),
    available        BOOLEAN      NOT NULL,
    http_status      INTEGER,
    response_time_ms BIGINT       NOT NULL,
    failure_category VARCHAR(32)  NOT NULL CHECK (
        failure_category IN (
            'NONE',
            'REPORTED_DOWN',
            'TIMEOUT',
            'CONNECTION_ERROR',
            'HTTP_4XX',
            'HTTP_5XX',
            'INVALID_RESPONSE',
            'UNKNOWN_ERROR'
        )
    ),
    error_message    VARCHAR(1000),
    raw_details      TEXT
);

CREATE INDEX IF NOT EXISTS idx_health_checks_app_time
    ON health_checks (app_id, checked_at);

CREATE INDEX IF NOT EXISTS idx_health_checks_category
    ON health_checks (failure_category);

CREATE TABLE IF NOT EXISTS downtime_periods (
    id                  BIGSERIAL PRIMARY KEY,
    app_id              BIGINT       NOT NULL REFERENCES apps(id) ON DELETE CASCADE,
    started_at          TIMESTAMPTZ  NOT NULL,
    ended_at            TIMESTAMPTZ,
    failure_category    VARCHAR(32)  NOT NULL CHECK (
        failure_category IN (
            'NONE',
            'REPORTED_DOWN',
            'TIMEOUT',
            'CONNECTION_ERROR',
            'HTTP_4XX',
            'HTTP_5XX',
            'INVALID_RESPONSE',
            'UNKNOWN_ERROR'
        )
    ),
    last_error_message  VARCHAR(1000),
    failed_checks_count INTEGER      NOT NULL DEFAULT 1 CHECK (failed_checks_count >= 1)
);

CREATE INDEX IF NOT EXISTS idx_downtime_app_start
    ON downtime_periods (app_id, started_at);

CREATE INDEX IF NOT EXISTS idx_downtime_app_end
    ON downtime_periods (app_id, ended_at);

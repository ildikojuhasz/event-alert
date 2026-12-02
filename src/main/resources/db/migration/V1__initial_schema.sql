CREATE TABLE alerts (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    criteria_symbol VARCHAR(64),
    min_abs_change_percent DOUBLE,
    min_magnitude DOUBLE,
    email_to VARCHAR(320),
    slack_enabled BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE alert_keywords (
    alert_id UUID NOT NULL,
    keyword_order INT NOT NULL,
    keyword VARCHAR(255) NOT NULL,
    PRIMARY KEY (alert_id, keyword_order),
    CONSTRAINT fk_alert_keywords_alert FOREIGN KEY (alert_id) REFERENCES alerts (id) ON DELETE CASCADE
);

CREATE TABLE events (
    id UUID PRIMARY KEY,
    source VARCHAR(255) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    title VARCHAR(1024) NOT NULL,
    summary VARCHAR(4096),
    symbol VARCHAR(64),
    change_percent DOUBLE,
    magnitude DOUBLE,
    processing_status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_events_source_external_id UNIQUE (source, external_id)
);

CREATE INDEX idx_events_processing_status ON events (processing_status);

CREATE TABLE delivery_records (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL,
    alert_id UUID NOT NULL,
    alert_name VARCHAR(255) NOT NULL,
    channel VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempted_at TIMESTAMP WITH TIME ZONE,
    error_message VARCHAR(1024),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_delivery_event FOREIGN KEY (event_id) REFERENCES events (id)
);

CREATE INDEX idx_delivery_records_event_id ON delivery_records (event_id);
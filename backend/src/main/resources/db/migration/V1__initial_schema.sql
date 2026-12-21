CREATE TABLE user_account (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    roles VARCHAR(200) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_user_tenant_username UNIQUE (tenant_id, username)
);

CREATE TABLE vehicle (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    plate_no VARCHAR(32) NOT NULL,
    vehicle_name VARCHAR(64) NOT NULL,
    vehicle_type VARCHAR(32) NOT NULL,
    edition VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    driver_name VARCHAR(64),
    latitude NUMERIC(10, 7) NOT NULL,
    longitude NUMERIC(10, 7) NOT NULL,
    speed_kph NUMERIC(6, 2) NOT NULL,
    last_seen_at TIMESTAMP(6),
    risk_level VARCHAR(16) NOT NULL,
    terminal_id VARCHAR(32),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_vehicle_tenant_plate UNIQUE (tenant_id, plate_no)
);

CREATE INDEX idx_vehicle_tenant_status ON vehicle (tenant_id, status);
CREATE INDEX idx_vehicle_tenant_type ON vehicle (tenant_id, vehicle_type);

CREATE TABLE alarm_event (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    vehicle_id VARCHAR(36) NOT NULL,
    alarm_type VARCHAR(32) NOT NULL,
    level VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    summary VARCHAR(300) NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL,
    assignee VARCHAR(64),
    handled_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_alarm_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE INDEX idx_alarm_tenant_occurred ON alarm_event (tenant_id, occurred_at);
CREATE INDEX idx_alarm_tenant_status ON alarm_event (tenant_id, status);

CREATE TABLE audit_log (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(36) NOT NULL,
    detail VARCHAR(500) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_audit_tenant_created ON audit_log (tenant_id, created_at);

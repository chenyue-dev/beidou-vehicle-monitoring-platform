CREATE TABLE alarm_rule_settings (
    tenant_id VARCHAR(64) PRIMARY KEY,
    speeding_threshold_kph DOUBLE PRECISION NOT NULL,
    offline_threshold_minutes INTEGER NOT NULL,
    parking_speed_threshold_kph DOUBLE PRECISION NOT NULL,
    parking_timeout_minutes INTEGER NOT NULL,
    fatigue_speed_threshold_kph DOUBLE PRECISION NOT NULL,
    fatigue_driving_limit_minutes INTEGER NOT NULL,
    geofence_enabled BOOLEAN NOT NULL,
    geofence_name VARCHAR(80) NOT NULL,
    geofence_min_latitude DOUBLE PRECISION NOT NULL,
    geofence_max_latitude DOUBLE PRECISION NOT NULL,
    geofence_min_longitude DOUBLE PRECISION NOT NULL,
    geofence_max_longitude DOUBLE PRECISION NOT NULL,
    updated_by VARCHAR(64),
    updated_at TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0
);

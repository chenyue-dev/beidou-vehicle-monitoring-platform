CREATE TABLE track_point (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    vehicle_id VARCHAR(36) NOT NULL,
    latitude NUMERIC(10, 7) NOT NULL,
    longitude NUMERIC(10, 7) NOT NULL,
    speed_kph NUMERIC(6, 2) NOT NULL,
    direction_degrees NUMERIC(6, 2) NOT NULL,
    reported_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_track_point_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE INDEX idx_track_point_vehicle_time
    ON track_point (tenant_id, vehicle_id, reported_at);

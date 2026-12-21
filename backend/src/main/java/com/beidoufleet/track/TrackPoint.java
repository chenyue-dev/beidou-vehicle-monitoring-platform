package com.beidoufleet.track;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "track_point")
public class TrackPoint {

    @Id
    private String id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "vehicle_id", nullable = false)
    private String vehicleId;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "speed_kph", nullable = false, precision = 6, scale = 2)
    private BigDecimal speedKph;

    @Column(name = "direction_degrees", nullable = false, precision = 6, scale = 2)
    private BigDecimal directionDegrees;

    @Column(name = "reported_at", nullable = false)
    private Instant reportedAt;

    protected TrackPoint() {
    }

    public TrackPoint(
            String id,
            String tenantId,
            String vehicleId,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal speedKph,
            BigDecimal directionDegrees,
            Instant reportedAt
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.vehicleId = vehicleId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.speedKph = speedKph;
        this.directionDegrees = directionDegrees;
        this.reportedAt = reportedAt;
    }

    public String getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public BigDecimal getSpeedKph() {
        return speedKph;
    }

    public BigDecimal getDirectionDegrees() {
        return directionDegrees;
    }

    public Instant getReportedAt() {
        return reportedAt;
    }
}

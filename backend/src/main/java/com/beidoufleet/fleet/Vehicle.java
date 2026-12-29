package com.beidoufleet.fleet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "vehicle")
public class Vehicle {

    @Id
    private String id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "plate_no", nullable = false)
    private String plateNo;

    @Column(name = "vehicle_name", nullable = false)
    private String vehicleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    private VehicleType vehicleType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceEdition edition;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VehicleStatus status;

    @Column(name = "driver_name")
    private String driverName;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "speed_kph", nullable = false, precision = 6, scale = 2)
    private BigDecimal speedKph;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false)
    private RiskLevel riskLevel;

    @Column(name = "terminal_id")
    private String terminalId;

    @Column(name = "parked_since")
    private Instant parkedSince;

    @Column(name = "driving_since")
    private Instant drivingSince;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Vehicle() {
    }

    public Vehicle(
            String id,
            String tenantId,
            String plateNo,
            String vehicleName,
            VehicleType vehicleType,
            ServiceEdition edition,
            VehicleStatus status,
            String driverName,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal speedKph,
            Instant lastSeenAt,
            RiskLevel riskLevel,
            String terminalId,
            Instant createdAt
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.plateNo = plateNo;
        this.vehicleName = vehicleName;
        this.vehicleType = vehicleType;
        this.edition = edition;
        this.status = status;
        this.driverName = driverName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.speedKph = speedKph;
        this.lastSeenAt = lastSeenAt;
        this.riskLevel = riskLevel;
        this.terminalId = terminalId;
        this.createdAt = createdAt;
    }

    public void moveTo(BigDecimal latitude, BigDecimal longitude, BigDecimal speedKph, Instant at) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.speedKph = speedKph;
        this.lastSeenAt = at;
        if (this.status == VehicleStatus.OFFLINE) {
            this.status = VehicleStatus.ONLINE;
        }
    }

    public void markRisk(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public void raiseRisk(RiskLevel riskLevel) {
        if (riskLevel.ordinal() > this.riskLevel.ordinal()) {
            this.riskLevel = riskLevel;
        }
    }

    public void bindTerminal(String terminalId) {
        this.terminalId = terminalId;
    }

    public void touch(Instant at) {
        this.lastSeenAt = at;
        if (this.status == VehicleStatus.OFFLINE) {
            this.status = VehicleStatus.ONLINE;
        }
    }

    public void markOffline() {
        this.status = VehicleStatus.OFFLINE;
        this.speedKph = BigDecimal.ZERO;
    }

    public Instant getParkedSince() {
        return parkedSince;
    }

    public void markParkedSince(Instant parkedSince) {
        this.parkedSince = parkedSince;
    }

    public void clearParkedSince() {
        this.parkedSince = null;
    }

    public Instant getDrivingSince() {
        return drivingSince;
    }

    public void markDrivingSince(Instant drivingSince) {
        this.drivingSince = drivingSince;
    }

    public void clearDrivingSince() {
        this.drivingSince = null;
    }

    public String getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getPlateNo() {
        return plateNo;
    }

    public String getVehicleName() {
        return vehicleName;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public ServiceEdition getEdition() {
        return edition;
    }

    public VehicleStatus getStatus() {
        return status;
    }

    public String getDriverName() {
        return driverName;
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

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public String getTerminalId() {
        return terminalId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

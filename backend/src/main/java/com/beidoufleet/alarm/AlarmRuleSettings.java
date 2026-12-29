package com.beidoufleet.alarm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "alarm_rule_settings")
public class AlarmRuleSettings {

    @Id
    @Column(name = "tenant_id", length = 64)
    private String tenantId;

    @Column(name = "speeding_threshold_kph", nullable = false)
    private double speedingThresholdKph;

    @Column(name = "offline_threshold_minutes", nullable = false)
    private int offlineThresholdMinutes;

    @Column(name = "parking_speed_threshold_kph", nullable = false)
    private double parkingSpeedThresholdKph;

    @Column(name = "parking_timeout_minutes", nullable = false)
    private int parkingTimeoutMinutes;

    @Column(name = "fatigue_speed_threshold_kph", nullable = false)
    private double fatigueSpeedThresholdKph;

    @Column(name = "fatigue_driving_limit_minutes", nullable = false)
    private int fatigueDrivingLimitMinutes;

    @Column(name = "geofence_enabled", nullable = false)
    private boolean geofenceEnabled;

    @Column(name = "geofence_name", nullable = false, length = 80)
    private String geofenceName;

    @Column(name = "geofence_min_latitude", nullable = false)
    private double geofenceMinLatitude;

    @Column(name = "geofence_max_latitude", nullable = false)
    private double geofenceMaxLatitude;

    @Column(name = "geofence_min_longitude", nullable = false)
    private double geofenceMinLongitude;

    @Column(name = "geofence_max_longitude", nullable = false)
    private double geofenceMaxLongitude;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Version
    private long version;

    protected AlarmRuleSettings() {
    }

    public AlarmRuleSettings(
            String tenantId,
            double speedingThresholdKph,
            int offlineThresholdMinutes,
            double parkingSpeedThresholdKph,
            int parkingTimeoutMinutes,
            double fatigueSpeedThresholdKph,
            int fatigueDrivingLimitMinutes,
            boolean geofenceEnabled,
            String geofenceName,
            double geofenceMinLatitude,
            double geofenceMaxLatitude,
            double geofenceMinLongitude,
            double geofenceMaxLongitude
    ) {
        this.tenantId = tenantId;
        this.speedingThresholdKph = speedingThresholdKph;
        this.offlineThresholdMinutes = offlineThresholdMinutes;
        this.parkingSpeedThresholdKph = parkingSpeedThresholdKph;
        this.parkingTimeoutMinutes = parkingTimeoutMinutes;
        this.fatigueSpeedThresholdKph = fatigueSpeedThresholdKph;
        this.fatigueDrivingLimitMinutes = fatigueDrivingLimitMinutes;
        this.geofenceEnabled = geofenceEnabled;
        this.geofenceName = geofenceName;
        this.geofenceMinLatitude = geofenceMinLatitude;
        this.geofenceMaxLatitude = geofenceMaxLatitude;
        this.geofenceMinLongitude = geofenceMinLongitude;
        this.geofenceMaxLongitude = geofenceMaxLongitude;
    }

    public void update(
            double speedingThresholdKph,
            int offlineThresholdMinutes,
            double parkingSpeedThresholdKph,
            int parkingTimeoutMinutes,
            double fatigueSpeedThresholdKph,
            int fatigueDrivingLimitMinutes,
            boolean geofenceEnabled,
            String geofenceName,
            double geofenceMinLatitude,
            double geofenceMaxLatitude,
            double geofenceMinLongitude,
            double geofenceMaxLongitude,
            String updatedBy,
            Instant updatedAt
    ) {
        this.speedingThresholdKph = speedingThresholdKph;
        this.offlineThresholdMinutes = offlineThresholdMinutes;
        this.parkingSpeedThresholdKph = parkingSpeedThresholdKph;
        this.parkingTimeoutMinutes = parkingTimeoutMinutes;
        this.fatigueSpeedThresholdKph = fatigueSpeedThresholdKph;
        this.fatigueDrivingLimitMinutes = fatigueDrivingLimitMinutes;
        this.geofenceEnabled = geofenceEnabled;
        this.geofenceName = geofenceName;
        this.geofenceMinLatitude = geofenceMinLatitude;
        this.geofenceMaxLatitude = geofenceMaxLatitude;
        this.geofenceMinLongitude = geofenceMinLongitude;
        this.geofenceMaxLongitude = geofenceMaxLongitude;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public String getTenantId() {
        return tenantId;
    }

    public double getSpeedingThresholdKph() {
        return speedingThresholdKph;
    }

    public int getOfflineThresholdMinutes() {
        return offlineThresholdMinutes;
    }

    public double getParkingSpeedThresholdKph() {
        return parkingSpeedThresholdKph;
    }

    public int getParkingTimeoutMinutes() {
        return parkingTimeoutMinutes;
    }

    public double getFatigueSpeedThresholdKph() {
        return fatigueSpeedThresholdKph;
    }

    public int getFatigueDrivingLimitMinutes() {
        return fatigueDrivingLimitMinutes;
    }

    public boolean isGeofenceEnabled() {
        return geofenceEnabled;
    }

    public String getGeofenceName() {
        return geofenceName;
    }

    public double getGeofenceMinLatitude() {
        return geofenceMinLatitude;
    }

    public double getGeofenceMaxLatitude() {
        return geofenceMaxLatitude;
    }

    public double getGeofenceMinLongitude() {
        return geofenceMinLongitude;
    }

    public double getGeofenceMaxLongitude() {
        return geofenceMaxLongitude;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}

package com.beidoufleet.alarm;

import java.time.Instant;

public record AlarmRuleSettingsView(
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
        Instant updatedAt,
        long version
) {
    public static AlarmRuleSettingsView from(AlarmRuleSettings settings) {
        return new AlarmRuleSettingsView(
                settings.getSpeedingThresholdKph(),
                settings.getOfflineThresholdMinutes(),
                settings.getParkingSpeedThresholdKph(),
                settings.getParkingTimeoutMinutes(),
                settings.getFatigueSpeedThresholdKph(),
                settings.getFatigueDrivingLimitMinutes(),
                settings.isGeofenceEnabled(),
                settings.getGeofenceName(),
                settings.getGeofenceMinLatitude(),
                settings.getGeofenceMaxLatitude(),
                settings.getGeofenceMinLongitude(),
                settings.getGeofenceMaxLongitude(),
                settings.getUpdatedBy(),
                settings.getUpdatedAt(),
                settings.getVersion()
        );
    }
}

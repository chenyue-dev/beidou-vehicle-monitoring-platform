package com.beidoufleet.alarm;

public record AlarmRuleSettingsRequest(
        Double speedingThresholdKph,
        Integer offlineThresholdMinutes,
        Double parkingSpeedThresholdKph,
        Integer parkingTimeoutMinutes,
        Double fatigueSpeedThresholdKph,
        Integer fatigueDrivingLimitMinutes,
        Boolean geofenceEnabled,
        String geofenceName,
        Double geofenceMinLatitude,
        Double geofenceMaxLatitude,
        Double geofenceMinLongitude,
        Double geofenceMaxLongitude
) {
}

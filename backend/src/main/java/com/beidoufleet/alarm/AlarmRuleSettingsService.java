package com.beidoufleet.alarm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class AlarmRuleSettingsService {

    private final AlarmRuleSettingsRepository settings;
    private final AuditLogRepository auditLogs;
    private final double defaultSpeedingThresholdKph;
    private final int defaultOfflineThresholdMinutes;
    private final double defaultParkingSpeedThresholdKph;
    private final int defaultParkingTimeoutMinutes;
    private final double defaultFatigueSpeedThresholdKph;
    private final int defaultFatigueDrivingLimitMinutes;
    private final String defaultGeofenceName;
    private final double defaultGeofenceMinLatitude;
    private final double defaultGeofenceMaxLatitude;
    private final double defaultGeofenceMinLongitude;
    private final double defaultGeofenceMaxLongitude;

    public AlarmRuleSettingsService(
            AlarmRuleSettingsRepository settings,
            AuditLogRepository auditLogs,
            @Value("${app.alarm.speeding-threshold-kph:40.0}") double defaultSpeedingThresholdKph,
            @Value("${app.alarm.offline-threshold:PT10M}") Duration defaultOfflineThreshold,
            @Value("${app.alarm.parking-speed-threshold-kph:1.0}") double defaultParkingSpeedThresholdKph,
            @Value("${app.alarm.parking-timeout:PT10M}") Duration defaultParkingTimeout,
            @Value("${app.alarm.fatigue-speed-threshold-kph:5.0}") double defaultFatigueSpeedThresholdKph,
            @Value("${app.alarm.fatigue-driving-limit:PT4H}") Duration defaultFatigueDrivingLimit,
            @Value("${app.geofence.name:高空作业禁行区}") String defaultGeofenceName,
            @Value("${app.geofence.min-latitude:30.895}") double defaultGeofenceMinLatitude,
            @Value("${app.geofence.max-latitude:30.900}") double defaultGeofenceMaxLatitude,
            @Value("${app.geofence.min-longitude:121.880}") double defaultGeofenceMinLongitude,
            @Value("${app.geofence.max-longitude:121.888}") double defaultGeofenceMaxLongitude
    ) {
        this.settings = settings;
        this.auditLogs = auditLogs;
        this.defaultSpeedingThresholdKph = defaultSpeedingThresholdKph;
        this.defaultOfflineThresholdMinutes = (int) Math.max(1, defaultOfflineThreshold.toMinutes());
        this.defaultParkingSpeedThresholdKph = defaultParkingSpeedThresholdKph;
        this.defaultParkingTimeoutMinutes = (int) Math.max(1, defaultParkingTimeout.toMinutes());
        this.defaultFatigueSpeedThresholdKph = defaultFatigueSpeedThresholdKph;
        this.defaultFatigueDrivingLimitMinutes = (int) Math.max(1, defaultFatigueDrivingLimit.toMinutes());
        this.defaultGeofenceName = defaultGeofenceName;
        this.defaultGeofenceMinLatitude = defaultGeofenceMinLatitude;
        this.defaultGeofenceMaxLatitude = defaultGeofenceMaxLatitude;
        this.defaultGeofenceMinLongitude = defaultGeofenceMinLongitude;
        this.defaultGeofenceMaxLongitude = defaultGeofenceMaxLongitude;
    }

    @Transactional(readOnly = true)
    public AlarmRuleSettings current(String tenantId) {
        return settings.findById(tenantId)
                .orElseGet(() -> new AlarmRuleSettings(
                        tenantId,
                        defaultSpeedingThresholdKph,
                        defaultOfflineThresholdMinutes,
                        defaultParkingSpeedThresholdKph,
                        defaultParkingTimeoutMinutes,
                        defaultFatigueSpeedThresholdKph,
                        defaultFatigueDrivingLimitMinutes,
                        true,
                        defaultGeofenceName,
                        defaultGeofenceMinLatitude,
                        defaultGeofenceMaxLatitude,
                        defaultGeofenceMinLongitude,
                        defaultGeofenceMaxLongitude
                ));
    }

    @Transactional(readOnly = true)
    public AlarmRuleSettingsView currentView(String tenantId) {
        return AlarmRuleSettingsView.from(current(tenantId));
    }

    @Transactional
    public AlarmRuleSettingsView update(String tenantId, AlarmRuleSettingsRequest request, String actor) {
        Validated values = validate(request);
        AlarmRuleSettings current = current(tenantId);
        Instant now = Instant.now();
        current.update(
                values.speedingThresholdKph(),
                values.offlineThresholdMinutes(),
                values.parkingSpeedThresholdKph(),
                values.parkingTimeoutMinutes(),
                values.fatigueSpeedThresholdKph(),
                values.fatigueDrivingLimitMinutes(),
                values.geofenceEnabled(),
                values.geofenceName(),
                values.geofenceMinLatitude(),
                values.geofenceMaxLatitude(),
                values.geofenceMinLongitude(),
                values.geofenceMaxLongitude(),
                actor,
                now
        );
        AlarmRuleSettings saved = settings.saveAndFlush(current);
        auditLogs.save(new AuditLog(
                UUID.randomUUID().toString(),
                tenantId,
                actor,
                "ALARM_SETTINGS_UPDATE",
                "ALARM_SETTINGS",
                tenantId,
                "更新报警规则：超速 " + values.speedingThresholdKph() + " km/h，离线 "
                        + values.offlineThresholdMinutes() + " 分钟，停车 "
                        + values.parkingTimeoutMinutes() + " 分钟，疲劳 "
                        + values.fatigueDrivingLimitMinutes() + " 分钟，围栏 "
                        + (values.geofenceEnabled() ? "启用（" + values.geofenceName() + "）" : "停用"),
                now
        ));
        return AlarmRuleSettingsView.from(saved);
    }

    private Validated validate(AlarmRuleSettingsRequest request) {
        if (request == null) {
            throw badRequest("报警规则配置不能为空");
        }
        if (request.speedingThresholdKph() == null
                || request.offlineThresholdMinutes() == null
                || request.parkingSpeedThresholdKph() == null
                || request.parkingTimeoutMinutes() == null
                || request.fatigueSpeedThresholdKph() == null
                || request.fatigueDrivingLimitMinutes() == null
                || request.geofenceEnabled() == null
                || request.geofenceName() == null
                || request.geofenceMinLatitude() == null
                || request.geofenceMaxLatitude() == null
                || request.geofenceMinLongitude() == null
                || request.geofenceMaxLongitude() == null) {
            throw badRequest("报警规则配置参数不完整");
        }
        double speeding = request.speedingThresholdKph();
        int offlineMinutes = request.offlineThresholdMinutes();
        double parkingSpeed = request.parkingSpeedThresholdKph();
        int parkingMinutes = request.parkingTimeoutMinutes();
        double fatigueSpeed = request.fatigueSpeedThresholdKph();
        int fatigueMinutes = request.fatigueDrivingLimitMinutes();
        double minLat = request.geofenceMinLatitude();
        double maxLat = request.geofenceMaxLatitude();
        double minLng = request.geofenceMinLongitude();
        double maxLng = request.geofenceMaxLongitude();
        String geofenceName = request.geofenceName().trim();
        requireFinite(speeding, "超速阈值");
        requireFinite(parkingSpeed, "停车速度阈值");
        requireFinite(fatigueSpeed, "疲劳速度阈值");
        requireFinite(minLat, "围栏最小纬度");
        requireFinite(maxLat, "围栏最大纬度");
        requireFinite(minLng, "围栏最小经度");
        requireFinite(maxLng, "围栏最大经度");
        if (speeding < 1 || speeding > 200) {
            throw badRequest("超速阈值需在 1–200 km/h 之间");
        }
        if (offlineMinutes < 1 || offlineMinutes > 1440) {
            throw badRequest("离线阈值需在 1–1440 分钟之间");
        }
        if (parkingSpeed < 0 || parkingSpeed > 50) {
            throw badRequest("停车速度阈值需在 0–50 km/h 之间");
        }
        if (parkingMinutes < 1 || parkingMinutes > 1440) {
            throw badRequest("停车时长阈值需在 1–1440 分钟之间");
        }
        if (fatigueSpeed < 0 || fatigueSpeed > 100) {
            throw badRequest("疲劳判定速度阈值需在 0–100 km/h 之间");
        }
        if (fatigueMinutes < 1 || fatigueMinutes > 1440) {
            throw badRequest("连续驾驶时长阈值需在 1–1440 分钟之间");
        }
        if (geofenceName.isEmpty() || geofenceName.length() > 60) {
            throw badRequest("围栏名称需为 1–60 个字符");
        }
        if (minLat < -90 || maxLat > 90 || minLat >= maxLat) {
            throw badRequest("围栏纬度范围需满足 -90 ≤ 最小纬度 < 最大纬度 ≤ 90");
        }
        if (minLng < -180 || maxLng > 180 || minLng >= maxLng) {
            throw badRequest("围栏经度范围需满足 -180 ≤ 最小经度 < 最大经度 ≤ 180");
        }
        return new Validated(
                speeding,
                offlineMinutes,
                parkingSpeed,
                parkingMinutes,
                fatigueSpeed,
                fatigueMinutes,
                request.geofenceEnabled(),
                geofenceName,
                minLat,
                maxLat,
                minLng,
                maxLng
        );
    }

    private void requireFinite(double value, String label) {
        if (!Double.isFinite(value)) {
            throw badRequest(label + "必须为有效数字");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record Validated(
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
    }
}

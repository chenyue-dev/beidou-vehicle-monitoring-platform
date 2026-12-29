package com.beidoufleet.alarm;

import com.beidoufleet.gateway.PositionIngestService;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationReport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:alarm-settings-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.alarm.offline-initial-delay-ms=3600000"
})
@Transactional
class AlarmRuleSettingsIntegrationTest {

    @Autowired
    private AlarmRuleSettingsService settingsService;

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private AlarmEventRepository alarms;

    @Autowired
    private AuditLogRepository auditLogs;

    @Test
    void updatedSpeedingThresholdAndGeofenceSettingAffectTheRules() {
        AlarmRuleSettingsView updated = settingsService.update(
                "demo-park",
                request(20.0, false, "测试禁行区"),
                "admin"
        );

        assertThat(updated.speedingThresholdKph()).isEqualTo(20.0);
        assertThat(updated.offlineThresholdMinutes()).isEqualTo(10);
        assertThat(updated.parkingTimeoutMinutes()).isEqualTo(10);
        assertThat(updated.fatigueDrivingLimitMinutes()).isEqualTo(240);
        assertThat(updated.geofenceEnabled()).isFalse();
        assertThat(updated.updatedBy()).isEqualTo("admin");
        assertThat(updated.updatedAt()).isNotNull();
        assertThat(settingsService.current("other-tenant").getSpeedingThresholdKph()).isEqualTo(40.0);
        assertThat(auditLogs.findTop100ByTenantIdOrderByCreatedAtDesc("demo-park"))
                .anySatisfy(log -> {
                    assertThat(log.getAction()).isEqualTo("ALARM_SETTINGS_UPDATE");
                    assertThat(log.getActor()).isEqualTo("admin");
                });

        positionIngestService.ingest(
                new Jt808Frame(0x0200, "013800000001", 1, new byte[0]),
                new Jt808LocationReport(
                        0,
                        3,
                        30.8970,
                        121.8840,
                        12,
                        25.0,
                        90,
                        Instant.now().minusSeconds(5),
                        true,
                        List.of()
                )
        );

        List<AlarmEvent> vehicleAlarms = alarms.findAll().stream()
                .filter(alarm -> "veh-001".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .toList();
        assertThat(vehicleAlarms)
                .filteredOn(alarm -> alarm.getAlarmType() == AlarmType.SPEEDING)
                .singleElement()
                .satisfies(alarm -> assertThat(alarm.getSummary()).contains("平台阈值 20.0"));
        assertThat(vehicleAlarms)
                .noneMatch(alarm -> alarm.getAlarmType() == AlarmType.GEOFENCE);
        assertThat(vehicleAlarms)
                .filteredOn(alarm -> alarm.getSource() == AlarmSource.PLATFORM_RULE)
                .isNotEmpty();

        AlarmRuleSettingsView secondUpdate = settingsService.update(
                "demo-park",
                request(22.0, false, "测试禁行区"),
                "admin"
        );
        assertThat(secondUpdate.version()).isEqualTo(1);
    }

    @Test
    void rejectsInvalidThresholds() {
        assertThatThrownBy(() -> settingsService.update(
                "demo-park",
                request(0.0, true, "测试禁行区"),
                "admin"
        ))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.getReason()).contains("超速阈值");
                });
        assertThatThrownBy(() -> settingsService.update(
                "demo-park",
                new AlarmRuleSettingsRequest(
                        40.0, 10, 1.0, 10, 5.0, 240, true, "  ",
                        30.895, 30.900, 121.880, 121.888
                ),
                "admin"
        ))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private AlarmRuleSettingsRequest request(
            double speedingThresholdKph,
            boolean geofenceEnabled,
            String geofenceName
    ) {
        return new AlarmRuleSettingsRequest(
                speedingThresholdKph,
                10,
                1.0,
                10,
                5.0,
                240,
                geofenceEnabled,
                geofenceName,
                30.895,
                30.900,
                121.880,
                121.888
        );
    }
}

package com.beidoufleet.alarm;

import com.beidoufleet.gateway.PositionIngestService;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationReport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:geofence-rule-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Transactional
class GeofenceRuleIntegrationTest {

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private AlarmEventRepository alarms;

    @Test
    void ingestInsideForbiddenZoneCreatesOneGeofenceAlarmPerVehicle() {
        Instant reportedAt = Instant.now();
        Jt808LocationReport inside = locationReport(30.8970, 121.8840, reportedAt);
        positionIngestService.ingest(frame("013800000001", 101), inside);
        positionIngestService.ingest(frame("013800000001", 102), inside);

        List<AlarmEvent> geofenceAlarms = alarms.findAll().stream()
                .filter(alarm -> "veh-001".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getAlarmType() == AlarmType.GEOFENCE)
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .toList();

        assertThat(geofenceAlarms).hasSize(1);
        assertThat(geofenceAlarms.getFirst().getLevel()).isEqualTo(AlarmLevel.HIGH);
        assertThat(geofenceAlarms.getFirst().getSummary()).contains("高空作业禁行区");
    }

    @Test
    void ingestOutsideForbiddenZoneDoesNotCreateGeofenceAlarm() {
        positionIngestService.ingest(
                frame("013800000002", 201),
                locationReport(30.9001, 121.9000, Instant.now())
        );

        long openGeofenceAlarms = alarms.findAll().stream()
                .filter(alarm -> "veh-002".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getAlarmType() == AlarmType.GEOFENCE)
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .count();

        assertThat(openGeofenceAlarms).isZero();
    }

    private Jt808Frame frame(String terminalId, int serial) {
        return new Jt808Frame(0x0200, terminalId, serial, new byte[0]);
    }

    private Jt808LocationReport locationReport(double latitude, double longitude, Instant reportedAt) {
        return new Jt808LocationReport(
                0,
                3,
                latitude,
                longitude,
                12,
                20,
                90,
                reportedAt,
                true,
                List.of()
        );
    }
}

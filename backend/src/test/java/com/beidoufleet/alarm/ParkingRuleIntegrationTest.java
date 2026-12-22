package com.beidoufleet.alarm;

import com.beidoufleet.gateway.PositionIngestService;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationReport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:parking-rule-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.alarm.offline-initial-delay-ms=3600000",
        "app.track.cleanup-initial-delay-ms=3600000"
})
@Transactional
class ParkingRuleIntegrationTest {

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private AlarmEventRepository alarms;

    @Test
    void stationaryVehicleEventuallyGetsOneParkingAlarm() {
        Instant now = Instant.now();
        ingest("013800000001", 1, 30.9300, 121.9050, 0.0, now.minus(15, ChronoUnit.MINUTES));
        assertThat(openParkingAlarms("veh-001")).isEmpty();

        ingest("013800000001", 2, 30.9300, 121.9050, 0.0, now.minus(2, ChronoUnit.MINUTES));
        assertThat(openParkingAlarms("veh-001"))
                .hasSize(1)
                .allSatisfy(alarm -> {
                    assertThat(alarm.getSummary()).contains("静止");
                    assertThat(alarm.getAlarmType()).isEqualTo(AlarmType.PARKING_TIMEOUT);
                });

        ingest("013800000001", 3, 30.9300, 121.9050, 0.0, now.minus(1, ChronoUnit.MINUTES));
        assertThat(openParkingAlarms("veh-001")).hasSize(1);
    }

    @Test
    void movingVehicleDoesNotTriggerParkingAlarm() {
        Instant now = Instant.now();
        ingest("013800000002", 10, 30.9300, 121.9050, 15.0, now.minus(15, ChronoUnit.MINUTES));
        ingest("013800000002", 11, 30.9300, 121.9050, 0.0, now.minus(2, ChronoUnit.MINUTES));

        assertThat(openParkingAlarms("veh-002")).isEmpty();
    }

    private List<AlarmEvent> openParkingAlarms(String vehicleId) {
        return alarms.findAll().stream()
                .filter(alarm -> vehicleId.equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getAlarmType() == AlarmType.PARKING_TIMEOUT)
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .toList();
    }

    private void ingest(
            String terminalId,
            int serial,
            double latitude,
            double longitude,
            double speedKph,
            Instant reportedAt
    ) {
        positionIngestService.ingest(
                new Jt808Frame(0x0200, terminalId, serial, new byte[0]),
                new Jt808LocationReport(
                        0,
                        3,
                        latitude,
                        longitude,
                        12,
                        speedKph,
                        90,
                        reportedAt,
                        true,
                        List.of()
                )
        );
    }
}

package com.beidoufleet.alarm;

import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.gateway.PositionIngestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:offline-rule-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.alarm.offline-initial-delay-ms=3600000"
})
@Transactional
class OfflineDetectionIntegrationTest {

    @Autowired
    private OfflineDetectionService offlineDetectionService;

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private VehicleRepository vehicles;

    @Autowired
    private AlarmEventRepository alarms;

    @Test
    void staleOnlineVehicleIsMarkedOfflineAndGetsOneAlarm() {
        Vehicle vehicle = vehicles.findByIdAndTenantId("veh-002", "demo-park").orElseThrow();
        vehicle.moveTo(
                vehicle.getLatitude(),
                vehicle.getLongitude(),
                BigDecimal.ZERO,
                Instant.now().minus(11, ChronoUnit.MINUTES)
        );
        vehicles.save(vehicle);

        offlineDetectionService.scan();
        offlineDetectionService.scan();

        Vehicle refreshed = vehicles.findByIdAndTenantId("veh-002", "demo-park").orElseThrow();
        assertThat(refreshed.getStatus()).isEqualTo(VehicleStatus.OFFLINE);
        List<AlarmEvent> offlineAlarms = alarms.findAll().stream()
                .filter(alarm -> "veh-002".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getAlarmType() == AlarmType.DEVICE_OFFLINE)
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .toList();
        assertThat(offlineAlarms).hasSize(1);
        assertThat(offlineAlarms.getFirst().getSummary()).contains("离线");
    }

    @Test
    void heartbeatReactivatesAnOfflineTerminalAndDoesNotCreateOfflineAlarm() {
        positionIngestService.heartbeat("013800000008");

        Vehicle refreshed = vehicles.findByIdAndTenantId("veh-008", "demo-park").orElseThrow();
        assertThat(refreshed.getStatus()).isEqualTo(VehicleStatus.ONLINE);
        assertThat(refreshed.getLastSeenAt()).isAfterOrEqualTo(Instant.now().minusSeconds(5));

        long alarmsBefore = alarms.count();
        offlineDetectionService.scan();
        assertThat(alarms.count()).isEqualTo(alarmsBefore);
        assertThat(vehicles.findByIdAndTenantId("veh-008", "demo-park").orElseThrow().getStatus())
                .isEqualTo(VehicleStatus.ONLINE);
    }
}

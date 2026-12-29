package com.beidoufleet.alarm;

import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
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
        "spring.datasource.url=jdbc:h2:mem:terminal-alarm-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.alarm.offline-initial-delay-ms=3600000"
})
@Transactional
class TerminalAlarmIntegrationTest {

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private AlarmEventRepository alarms;

    @Autowired
    private VehicleRepository vehicles;

    @Test
    void terminalAlarmBitsBecomeSourceAttributedAlarmsAndAreDeduplicated() {
        Instant reportedAt = Instant.now().minusSeconds(5);
        Jt808LocationReport report = new Jt808LocationReport(
                0x00000023,
                3,
                30.9300,
                121.9050,
                12,
                20.0,
                90,
                reportedAt,
                true,
                List.of("紧急报警", "超速报警", "GNSS 模块故障", "GNSS 天线未接或被剪断")
        );

        positionIngestService.ingest(frame("013800000001", 1), report);

        List<AlarmEvent> created = alarms.findAll().stream()
                .filter(alarm -> "veh-001".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getSource() == AlarmSource.TERMINAL_REPORT)
                .toList();
        assertThat(created).hasSize(3);
        assertThat(created)
                .filteredOn(alarm -> alarm.getAlarmType() == AlarmType.EMERGENCY_SOS)
                .singleElement()
                .satisfies(alarm -> {
                    assertThat(alarm.getLevel()).isEqualTo(AlarmLevel.CRITICAL);
                    assertThat(alarm.getStatus()).isEqualTo(AlarmStatus.OPEN);
                    assertThat(alarm.getSummary()).contains("紧急报警");
                    assertThat(alarm.getSource()).isEqualTo(AlarmSource.TERMINAL_REPORT);
                });
        assertThat(created)
                .filteredOn(alarm -> alarm.getAlarmType() == AlarmType.SPEEDING)
                .singleElement()
                .satisfies(alarm -> assertThat(alarm.getSource()).isEqualTo(AlarmSource.TERMINAL_REPORT));
        assertThat(created)
                .filteredOn(alarm -> alarm.getAlarmType() == AlarmType.DEVICE_FAULT)
                .singleElement()
                .satisfies(alarm -> {
                    assertThat(alarm.getSummary()).contains("GNSS 模块故障", "GNSS 天线未接或被剪断");
                    assertThat(alarm.getLevel()).isEqualTo(AlarmLevel.MEDIUM);
                });
        Vehicle refreshed = vehicles.findById("veh-001").orElseThrow();
        assertThat(refreshed.getRiskLevel()).isEqualTo(RiskLevel.HIGH);

        positionIngestService.ingest(frame("013800000001", 2), report);

        long terminalAlarmCount = alarms.findAll().stream()
                .filter(alarm -> "veh-001".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getSource() == AlarmSource.TERMINAL_REPORT)
                .count();
        assertThat(terminalAlarmCount).isEqualTo(3);
    }

    @Test
    void platformSpeedRuleStillWorksWithoutTerminalAlarmBits() {
        positionIngestService.ingest(frame("013800000002", 10), new Jt808LocationReport(
                0,
                3,
                30.9300,
                121.9050,
                12,
                50.0,
                90,
                Instant.now().minusSeconds(5),
                true,
                List.of()
        ));

        assertThat(alarms.findAll().stream()
                .filter(alarm -> "veh-002".equals(alarm.getVehicleId()))
                .filter(alarm -> alarm.getAlarmType() == AlarmType.SPEEDING)
                .filter(alarm -> alarm.getStatus() != AlarmStatus.RESOLVED)
                .toList())
                .singleElement()
                .satisfies(alarm -> {
                    assertThat(alarm.getSource()).isEqualTo(AlarmSource.PLATFORM_RULE);
                    assertThat(alarm.getSummary()).contains("平台阈值 40.0");
                });
    }

    private Jt808Frame frame(String terminalId, int serial) {
        return new Jt808Frame(0x0200, terminalId, serial, new byte[0]);
    }
}

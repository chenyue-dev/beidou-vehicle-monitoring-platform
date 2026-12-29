package com.beidoufleet.track;

import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmRuleSettingsService;
import com.beidoufleet.alarm.GeofenceService;
import com.beidoufleet.alarm.FatigueRuleService;
import com.beidoufleet.alarm.ParkingRuleService;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.gateway.PositionIngestService;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationReport;
import com.beidoufleet.simulation.SimulationService;
import com.beidoufleet.simulation.DemoRouteRegistry;
import com.beidoufleet.stream.FleetEventService;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "app.track.max-points=2",
        "spring.datasource.url=jdbc:h2:mem:track-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Transactional
class TrackPointIntegrationTest {

    @Autowired
    private PositionIngestService positionIngestService;

    @Autowired
    private TrackPointRepository trackPoints;

    @Autowired
    private TrackService trackService;

    @Autowired
    private VehicleRepository vehicles;

    @Autowired
    private AlarmEventRepository alarms;

    @Autowired
    private FleetEventService events;

    @Autowired
    private GeofenceService geofenceService;

    @Autowired
    private ParkingRuleService parkingRuleService;

    @Autowired
    private FatigueRuleService fatigueRuleService;

    @Autowired
    private AlarmRuleSettingsService ruleSettings;

    @Autowired
    private DemoRouteRegistry routeRegistry;

    @Test
    void jt808PositionIsStoredWithTerminalTimeAndDirection() {
        Instant reportedAt = Instant.now().minus(2, ChronoUnit.SECONDS);
        positionIngestService.ingest(
                new Jt808Frame(0x0200, "013800000001", 11, new byte[0]),
                new Jt808LocationReport(
                        0,
                        3,
                        30.9141,
                        121.8872,
                        12,
                        43.5,
                        218,
                        reportedAt,
                        true,
                        List.of()
                )
        );

        List<TrackPoint> stored = trackPoints.findAllByTenantIdAndVehicleIdOrderByReportedAtAsc(
                "demo-park",
                "veh-001"
        );
        assertThat(stored).hasSize(1);
        TrackPoint point = stored.getFirst();
        assertThat(point.getTenantId()).isEqualTo("demo-park");
        assertThat(point.getLatitude()).isEqualByComparingTo("30.9141000");
        assertThat(point.getLongitude()).isEqualByComparingTo("121.8872000");
        assertThat(point.getSpeedKph()).isEqualByComparingTo("43.50");
        assertThat(point.getDirectionDegrees()).isEqualByComparingTo("218.00");
        assertThat(point.getReportedAt()).isEqualTo(reportedAt);
    }

    @Test
    void simulationTickWritesTrackPointsForOnlineVehicles() {
        long before = trackPoints.count();
        SimulationService simulation = new SimulationService(
                vehicles,
                alarms,
                new TrackPointService(trackPoints),
                events,
                geofenceService,
                parkingRuleService,
                fatigueRuleService,
                ruleSettings,
                routeRegistry,
                "demo-park",
                true
        );

        simulation.tick();

        assertThat(trackPoints.count()).isGreaterThan(before);
        for (Vehicle vehicle : vehicles.findAllByTenantIdAndStatus("demo-park", VehicleStatus.ONLINE)) {
            assertThat(routeRegistry.distanceToRouteMeters(
                    vehicle.getId(),
                    vehicle.getLatitude().doubleValue(),
                    vehicle.getLongitude().doubleValue()
            )).isLessThan(5d);
        }
    }

    @Test
    void rejectsQueryRangesLongerThanConfiguredMaximum() {
        Instant to = Instant.now();
        Instant from = to.minus(32, ChronoUnit.DAYS);

        assertThatThrownBy(() -> trackService.query("demo-park", "veh-001", from, to))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.getReason()).contains("最长");
                });
    }

    @Test
    void acceptsThirtyDayRange() {
        Instant to = Instant.now();
        Instant from = to.minus(30, ChronoUnit.DAYS);

        TrackResponse response = trackService.query("demo-park", "veh-001", from, to);

        assertThat(response.pointCount()).isZero();
        assertThat(response.downsampled()).isFalse();
    }

    @Test
    void downsamplesQueriesThatExceedConfiguredPointLimit() {
        Instant now = Instant.now();
        for (int index = 0; index < 3; index++) {
            trackPoints.save(new TrackPoint(
                    UUID.randomUUID().toString(),
                    "demo-park",
                    "veh-001",
                    BigDecimal.valueOf(30.91 + index * 0.0001),
                    BigDecimal.valueOf(121.88 + index * 0.0001),
                    BigDecimal.TEN,
                    BigDecimal.valueOf(90),
                    now.plusSeconds(index)
            ));
        }

        TrackResponse response = trackService.query(
                "demo-park",
                "veh-001",
                now.minusSeconds(1),
                now.plusSeconds(10)
        );

        assertThat(response.downsampled()).isTrue();
        assertThat(response.samplingStride()).isEqualTo(2);
        assertThat(response.rawPointCount()).isEqualTo(3);
        assertThat(response.pointCount()).isEqualTo(2);
        assertThat(response.pointCount()).isEqualTo(response.points().size());
        assertThat(response.points().getFirst().reportedAt()).isEqualTo(now);
        assertThat(response.points().getLast().reportedAt()).isEqualTo(now.plusSeconds(2));
    }
}

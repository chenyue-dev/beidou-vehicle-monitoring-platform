package com.beidoufleet.simulation;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.alarm.AlarmType;
import com.beidoufleet.alarm.GeofenceService;
import com.beidoufleet.alarm.FatigueRuleService;
import com.beidoufleet.alarm.ParkingRuleService;
import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.stream.FleetEventService;
import com.beidoufleet.track.TrackPointService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class SimulationService {

    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final TrackPointService trackPoints;
    private final FleetEventService events;
    private final GeofenceService geofenceService;
    private final ParkingRuleService parkingRuleService;
    private final FatigueRuleService fatigueRuleService;
    private final DemoRouteRegistry routeRegistry;
    private final String tenantId;
    private final boolean enabled;
    private final Instant simulationStart = Instant.now();

    public SimulationService(
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            TrackPointService trackPoints,
            FleetEventService events,
            GeofenceService geofenceService,
            ParkingRuleService parkingRuleService,
            FatigueRuleService fatigueRuleService,
            DemoRouteRegistry routeRegistry,
            @Value("${app.demo.tenant-id}") String tenantId,
            @Value("${app.demo.simulation-enabled}") boolean enabled
    ) {
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.trackPoints = trackPoints;
        this.events = events;
        this.geofenceService = geofenceService;
        this.parkingRuleService = parkingRuleService;
        this.fatigueRuleService = fatigueRuleService;
        this.routeRegistry = routeRegistry;
        this.tenantId = tenantId;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.demo.simulation-interval:5000}")
    @Transactional
    public void tick() {
        if (!enabled) {
            return;
        }
        Instant now = Instant.now();
        double elapsedSeconds = Duration.between(simulationStart, now).toMillis() / 1000d;
        List<Vehicle> fleet = vehicles.findAllByTenantIdAndStatus(tenantId, VehicleStatus.ONLINE);
        for (Vehicle vehicle : fleet) {
            DemoRouteRegistry.Assignment assignment = routeRegistry.assignmentFor(vehicle.getId()).orElse(null);
            if (assignment == null) {
                continue;
            }
            DemoRouteRegistry.RoutePosition position = routeRegistry.positionFor(vehicle.getId(), elapsedSeconds);
            ThreadLocalRandom random = ThreadLocalRandom.current();
            BigDecimal speed = BigDecimal.valueOf(assignment.speedKph()).setScale(2, RoundingMode.HALF_UP);
            Instant reportedAt = now;
            vehicle.moveTo(
                    BigDecimal.valueOf(position.latitude()).setScale(7, RoundingMode.HALF_UP),
                    BigDecimal.valueOf(position.longitude()).setScale(7, RoundingMode.HALF_UP),
                    speed,
                    reportedAt
            );
            Vehicle saved = vehicles.save(vehicle);
            trackPoints.record(
                    saved,
                    reportedAt,
                    BigDecimal.valueOf(position.directionDegrees()).setScale(2, RoundingMode.HALF_UP)
            );
            geofenceService.evaluate(saved, reportedAt);
            parkingRuleService.evaluate(saved, reportedAt);
            fatigueRuleService.evaluate(saved, reportedAt);
            events.publishVehicle(tenantId, saved);

            if (speed.doubleValue() > 45 && random.nextDouble() < 0.08
                    && !alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                    tenantId,
                    vehicle.getId(),
                    AlarmType.SPEEDING,
                    AlarmStatus.RESOLVED
            )) {
                createSpeedingAlarm(vehicle);
            }
        }
    }

    public void createSpeedingAlarm(Vehicle vehicle) {
        Instant now = Instant.now();
        vehicle.markRisk(RiskLevel.HIGH);
        AlarmEvent saved = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                tenantId,
                vehicle.getId(),
                AlarmType.SPEEDING,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "车辆速度 " + vehicle.getSpeedKph() + " km/h，超过园区限速",
                now,
                null,
                null,
                now
        ));
        events.publishAlarm(tenantId, saved, vehicle);
    }

}

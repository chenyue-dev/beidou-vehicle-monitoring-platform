package com.beidoufleet.alarm;

import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.stream.FleetEventService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Creates one PARKING_TIMEOUT alarm when a terminal reports a low speed for
 * longer than the configured duration.
 */
@Service
public class ParkingRuleService {

    private final AlarmEventRepository alarms;
    private final FleetEventService events;
    private final double speedThresholdKph;
    private final Duration parkingTimeout;

    public ParkingRuleService(
            AlarmEventRepository alarms,
            FleetEventService events,
            @Value("${app.alarm.parking-speed-threshold-kph:1.0}") double speedThresholdKph,
            @Value("${app.alarm.parking-timeout:PT10M}") Duration parkingTimeout
    ) {
        this.alarms = alarms;
        this.events = events;
        this.speedThresholdKph = speedThresholdKph;
        this.parkingTimeout = parkingTimeout;
    }

    public boolean evaluate(Vehicle vehicle, Instant reportedAt) {
        if (vehicle.getSpeedKph().doubleValue() > speedThresholdKph) {
            vehicle.clearParkedSince();
            return false;
        }
        Instant parkedSince = vehicle.getParkedSince();
        if (parkedSince == null || reportedAt.isBefore(parkedSince)) {
            vehicle.markParkedSince(reportedAt);
            return false;
        }
        if (Duration.between(parkedSince, reportedAt).compareTo(parkingTimeout) < 0) {
            return false;
        }
        if (alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.PARKING_TIMEOUT,
                AlarmStatus.RESOLVED
        )) {
            return false;
        }
        vehicle.markRisk(RiskLevel.WATCH);
        AlarmEvent alarm = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.PARKING_TIMEOUT,
                AlarmLevel.MEDIUM,
                AlarmStatus.OPEN,
                "车辆静止超过 " + Math.max(1, parkingTimeout.toMinutes()) + " 分钟",
                reportedAt,
                null,
                null,
                Instant.now()
        ));
        events.publishAlarm(vehicle.getTenantId(), alarm, vehicle);
        return true;
    }
}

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
 * A simplified continuous-driving rule. The timer resets whenever the
 * terminal reports a low speed.
 */
@Service
public class FatigueRuleService {

    private final AlarmEventRepository alarms;
    private final FleetEventService events;
    private final double speedThresholdKph;
    private final Duration drivingLimit;

    public FatigueRuleService(
            AlarmEventRepository alarms,
            FleetEventService events,
            @Value("${app.alarm.fatigue-speed-threshold-kph:5.0}") double speedThresholdKph,
            @Value("${app.alarm.fatigue-driving-limit:PT4H}") Duration drivingLimit
    ) {
        this.alarms = alarms;
        this.events = events;
        this.speedThresholdKph = speedThresholdKph;
        this.drivingLimit = drivingLimit;
    }

    public boolean evaluate(Vehicle vehicle, Instant reportedAt) {
        if (vehicle.getSpeedKph().doubleValue() <= speedThresholdKph) {
            vehicle.clearDrivingSince();
            return false;
        }
        Instant drivingSince = vehicle.getDrivingSince();
        if (drivingSince == null || reportedAt.isBefore(drivingSince)) {
            vehicle.markDrivingSince(reportedAt);
            return false;
        }
        if (Duration.between(drivingSince, reportedAt).compareTo(drivingLimit) < 0) {
            return false;
        }
        if (alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.FATIGUE,
                AlarmStatus.RESOLVED
        )) {
            return false;
        }
        vehicle.markRisk(RiskLevel.HIGH);
        AlarmEvent alarm = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.FATIGUE,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "连续驾驶超过 " + describe(drivingLimit),
                reportedAt,
                null,
                null,
                Instant.now()
        ));
        events.publishAlarm(vehicle.getTenantId(), alarm, vehicle);
        return true;
    }

    private String describe(Duration duration) {
        long hours = duration.toHours();
        if (hours > 0 && duration.minusHours(hours).isZero()) {
            return hours + " 小时";
        }
        return Math.max(1, duration.toMinutes()) + " 分钟";
    }
}

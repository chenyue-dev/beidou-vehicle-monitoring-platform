package com.beidoufleet.alarm;

import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.stream.FleetEventService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * A deliberately small geofence rule for the demo park. Vehicles entering
 * the configured forbidden rectangle get one unresolved GEOFENCE alarm.
 */
@Service
public class GeofenceService {

    private final AlarmEventRepository alarms;
    private final FleetEventService events;
    private final String zoneName;
    private final double minLatitude;
    private final double maxLatitude;
    private final double minLongitude;
    private final double maxLongitude;

    public GeofenceService(
            AlarmEventRepository alarms,
            FleetEventService events,
            @Value("${app.geofence.name:高空作业禁行区}") String zoneName,
            @Value("${app.geofence.min-latitude:30.895}") double minLatitude,
            @Value("${app.geofence.max-latitude:30.900}") double maxLatitude,
            @Value("${app.geofence.min-longitude:121.880}") double minLongitude,
            @Value("${app.geofence.max-longitude:121.888}") double maxLongitude
    ) {
        this.alarms = alarms;
        this.events = events;
        this.zoneName = zoneName;
        this.minLatitude = minLatitude;
        this.maxLatitude = maxLatitude;
        this.minLongitude = minLongitude;
        this.maxLongitude = maxLongitude;
    }

    public boolean contains(Vehicle vehicle) {
        double latitude = vehicle.getLatitude().doubleValue();
        double longitude = vehicle.getLongitude().doubleValue();
        return latitude >= minLatitude && latitude <= maxLatitude
                && longitude >= minLongitude && longitude <= maxLongitude;
    }

    /**
     * Creates an alarm when a vehicle enters the forbidden zone and has no
     * unresolved geofence alarm yet.
     */
    public boolean evaluate(Vehicle vehicle, Instant occurredAt) {
        if (!contains(vehicle)) {
            return false;
        }
        if (alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.GEOFENCE,
                AlarmStatus.RESOLVED
        )) {
            return false;
        }
        vehicle.markRisk(RiskLevel.HIGH);
        AlarmEvent saved = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.GEOFENCE,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "车辆进入" + zoneName,
                occurredAt,
                null,
                null,
                Instant.now()
        ));
        events.publishAlarm(vehicle.getTenantId(), saved, vehicle);
        return true;
    }
}

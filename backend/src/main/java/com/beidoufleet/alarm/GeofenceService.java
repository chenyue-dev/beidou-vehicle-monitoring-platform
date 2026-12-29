package com.beidoufleet.alarm;

import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.stream.FleetEventService;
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
    private final AlarmRuleSettingsService ruleSettings;

    public GeofenceService(
            AlarmEventRepository alarms,
            FleetEventService events,
            AlarmRuleSettingsService ruleSettings
    ) {
        this.alarms = alarms;
        this.events = events;
        this.ruleSettings = ruleSettings;
    }

    public boolean contains(Vehicle vehicle) {
        AlarmRuleSettings settings = ruleSettings.current(vehicle.getTenantId());
        if (!settings.isGeofenceEnabled()) {
            return false;
        }
        double latitude = vehicle.getLatitude().doubleValue();
        double longitude = vehicle.getLongitude().doubleValue();
        return latitude >= settings.getGeofenceMinLatitude()
                && latitude <= settings.getGeofenceMaxLatitude()
                && longitude >= settings.getGeofenceMinLongitude()
                && longitude <= settings.getGeofenceMaxLongitude();
    }

    /**
     * Creates an alarm when a vehicle enters the forbidden zone and has no
     * unresolved geofence alarm yet.
     */
    public boolean evaluate(Vehicle vehicle, Instant occurredAt) {
        AlarmRuleSettings settings = ruleSettings.current(vehicle.getTenantId());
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
        vehicle.raiseRisk(RiskLevel.HIGH);
        AlarmEvent saved = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                vehicle.getTenantId(),
                vehicle.getId(),
                AlarmType.GEOFENCE,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "车辆进入" + settings.getGeofenceName(),
                occurredAt,
                null,
                null,
                Instant.now()
        ));
        events.publishAlarm(vehicle.getTenantId(), saved, vehicle);
        return true;
    }
}

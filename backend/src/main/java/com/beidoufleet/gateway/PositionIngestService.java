package com.beidoufleet.gateway;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.alarm.AlarmType;
import com.beidoufleet.alarm.GeofenceService;
import com.beidoufleet.alarm.FatigueRuleService;
import com.beidoufleet.alarm.ParkingRuleService;
import com.beidoufleet.alarm.AlarmRuleSettings;
import com.beidoufleet.alarm.AlarmRuleSettingsService;
import com.beidoufleet.alarm.TerminalAlarmService;
import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationReport;
import com.beidoufleet.stream.FleetEventService;
import com.beidoufleet.track.TrackPointService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Service
public class PositionIngestService {

    private static final Logger log = LoggerFactory.getLogger(PositionIngestService.class);

    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final TrackPointService trackPoints;
    private final FleetEventService events;
    private final GeofenceService geofenceService;
    private final ParkingRuleService parkingRuleService;
    private final FatigueRuleService fatigueRuleService;
    private final AlarmRuleSettingsService ruleSettings;
    private final TerminalAlarmService terminalAlarms;
    private final String tenantId;

    public PositionIngestService(
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            TrackPointService trackPoints,
            FleetEventService events,
            GeofenceService geofenceService,
            ParkingRuleService parkingRuleService,
            FatigueRuleService fatigueRuleService,
            AlarmRuleSettingsService ruleSettings,
            TerminalAlarmService terminalAlarms,
            @Value("${app.demo.tenant-id}") String tenantId
    ) {
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.trackPoints = trackPoints;
        this.events = events;
        this.geofenceService = geofenceService;
        this.parkingRuleService = parkingRuleService;
        this.fatigueRuleService = fatigueRuleService;
        this.ruleSettings = ruleSettings;
        this.terminalAlarms = terminalAlarms;
        this.tenantId = tenantId;
    }

    @Transactional
    public void ingest(Jt808Frame frame, Jt808LocationReport location) {
        Vehicle vehicle = vehicles.findByTenantIdAndTerminalId(tenantId, frame.terminalId())
                .orElse(null);
        if (vehicle == null) {
            log.warn("Ignoring unbound JT/T 808 terminal {}", frame.terminalId());
            return;
        }

        Instant reportedAt = location.reportedAt().isAfter(Instant.now().plusSeconds(60))
                ? Instant.now()
                : location.reportedAt();
        vehicle.moveTo(
                BigDecimal.valueOf(location.latitude()).setScale(7, RoundingMode.HALF_UP),
                BigDecimal.valueOf(location.longitude()).setScale(7, RoundingMode.HALF_UP),
                BigDecimal.valueOf(location.speedKph()).setScale(2, RoundingMode.HALF_UP),
                reportedAt
        );
        AlarmRuleSettings settings = ruleSettings.current(tenantId);
        if (location.speedKph() > settings.getSpeedingThresholdKph()) {
            vehicle.raiseRisk(RiskLevel.HIGH);
        }
        Vehicle saved = vehicles.save(vehicle);
        terminalAlarms.evaluate(saved, location, reportedAt);
        if (location.speedKph() > settings.getSpeedingThresholdKph()) {
            createOverspeedAlarmIfAbsent(
                    saved,
                    location.speedKph(),
                    settings.getSpeedingThresholdKph(),
                    reportedAt
            );
        }
        trackPoints.record(
                saved,
                saved.getLatitude(),
                saved.getLongitude(),
                saved.getSpeedKph(),
                BigDecimal.valueOf(location.directionDegrees()).setScale(2, RoundingMode.HALF_UP),
                reportedAt
        );
        geofenceService.evaluate(saved, reportedAt);
        parkingRuleService.evaluate(saved, reportedAt);
        fatigueRuleService.evaluate(saved, reportedAt);
        events.publishVehicle(tenantId, saved);
        log.info("JT/T 808 position accepted: terminal={}, messageSerial={}, lat={}, lng={}, speed={}",
                frame.terminalId(), frame.serialNumber(), location.latitude(), location.longitude(), location.speedKph());
    }

    @Transactional
    public void heartbeat(String terminalId) {
        vehicles.findByTenantIdAndTerminalId(tenantId, terminalId).ifPresent(vehicle -> {
            vehicle.touch(Instant.now());
            Vehicle saved = vehicles.save(vehicle);
            events.publishVehicle(tenantId, saved);
        });
    }

    @Transactional(readOnly = true)
    public boolean isBoundTerminal(String terminalId) {
        return vehicles.findByTenantIdAndTerminalId(tenantId, terminalId).isPresent();
    }

    private void createOverspeedAlarmIfAbsent(
            Vehicle vehicle,
            double speed,
            double thresholdKph,
            Instant reportedAt
    ) {
        if (alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                tenantId,
                vehicle.getId(),
                AlarmType.SPEEDING,
                AlarmStatus.RESOLVED
        )) {
            return;
        }
        AlarmEvent saved = alarms.save(new AlarmEvent(
                UUID.randomUUID().toString(),
                tenantId,
                vehicle.getId(),
                AlarmType.SPEEDING,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "终端上报速度 " + speed + " km/h，超过平台阈值 " + thresholdKph + " km/h",
                reportedAt,
                null,
                null,
                Instant.now()
        ));
        events.publishAlarm(tenantId, saved, vehicle);
    }
}

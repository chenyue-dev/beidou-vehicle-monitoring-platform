package com.beidoufleet.alarm;

import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.stream.FleetEventService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OfflineDetectionService {

    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final FleetEventService events;
    private final AlarmRuleSettingsService ruleSettings;

    public OfflineDetectionService(
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            FleetEventService events,
            AlarmRuleSettingsService ruleSettings
    ) {
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.events = events;
        this.ruleSettings = ruleSettings;
    }

    @Scheduled(
            fixedDelayString = "${app.alarm.offline-check-interval-ms:60000}",
            initialDelayString = "${app.alarm.offline-initial-delay-ms:60000}"
    )
    @Transactional
    public void scan() {
        Instant now = Instant.now();
        Map<String, AlarmRuleSettings> settingsByTenant = new HashMap<>();
        List<Vehicle> activeVehicles = vehicles.findAllByStatusIn(
                List.of(VehicleStatus.ONLINE, VehicleStatus.IDLE)
        );
        for (Vehicle vehicle : activeVehicles) {
            AlarmRuleSettings settings = settingsByTenant.computeIfAbsent(
                    vehicle.getTenantId(),
                    ruleSettings::current
            );
            Duration offlineThreshold = Duration.ofMinutes(settings.getOfflineThresholdMinutes());
            Instant cutoff = now.minus(offlineThreshold);
            if (vehicle.getLastSeenAt() == null || !vehicle.getLastSeenAt().isBefore(cutoff)) {
                continue;
            }
            vehicle.markOffline();
            Vehicle saved = vehicles.save(vehicle);
            if (!alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                    saved.getTenantId(),
                    saved.getId(),
                    AlarmType.DEVICE_OFFLINE,
                    AlarmStatus.RESOLVED
            )) {
                AlarmEvent alarm = alarms.save(new AlarmEvent(
                        UUID.randomUUID().toString(),
                        saved.getTenantId(),
                        saved.getId(),
                        AlarmType.DEVICE_OFFLINE,
                        AlarmLevel.MEDIUM,
                        AlarmStatus.OPEN,
                        "车载终端离线超过 " + Math.max(1, offlineThreshold.toMinutes()) + " 分钟",
                        now,
                        null,
                        null,
                        now
                ));
                events.publishAlarm(saved.getTenantId(), alarm, saved);
            }
            events.publishVehicle(saved.getTenantId(), saved);
        }
    }
}

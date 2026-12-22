package com.beidoufleet.alarm;

import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.stream.FleetEventService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OfflineDetectionService {

    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final FleetEventService events;
    private final Duration offlineThreshold;

    public OfflineDetectionService(
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            FleetEventService events,
            @Value("${app.alarm.offline-threshold:PT10M}") Duration offlineThreshold
    ) {
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.events = events;
        this.offlineThreshold = offlineThreshold;
    }

    @Scheduled(
            fixedDelayString = "${app.alarm.offline-check-interval-ms:60000}",
            initialDelayString = "${app.alarm.offline-initial-delay-ms:60000}"
    )
    @Transactional
    public void scan() {
        Instant now = Instant.now();
        Instant cutoff = now.minus(offlineThreshold);
        List<Vehicle> staleVehicles = vehicles.findAllByStatusInAndLastSeenAtBefore(
                List.of(VehicleStatus.ONLINE, VehicleStatus.IDLE),
                cutoff
        );
        for (Vehicle vehicle : staleVehicles) {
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

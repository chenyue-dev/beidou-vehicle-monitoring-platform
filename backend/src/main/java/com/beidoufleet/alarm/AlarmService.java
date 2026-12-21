package com.beidoufleet.alarm;

import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AlarmService {

    private final AlarmEventRepository alarms;
    private final VehicleRepository vehicles;
    private final AuditLogRepository auditLogs;
    private final CurrentUser currentUser;

    public AlarmService(
            AlarmEventRepository alarms,
            VehicleRepository vehicles,
            AuditLogRepository auditLogs,
            CurrentUser currentUser
    ) {
        this.alarms = alarms;
        this.vehicles = vehicles;
        this.auditLogs = auditLogs;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<AlarmView> latest() {
        String tenantId = currentUser.tenantId();
        List<AlarmEvent> events = alarms.findTop50ByTenantIdOrderByOccurredAtDesc(tenantId);
        Map<String, Vehicle> vehicleIndex = vehicles.findAllByTenantIdOrderByPlateNo(tenantId).stream()
                .collect(Collectors.toMap(Vehicle::getId, Function.identity()));
        return events.stream()
                .map(event -> toView(event, vehicleIndex.get(event.getVehicleId())))
                .toList();
    }

    @Transactional
    public AlarmView acknowledge(String id) {
        return changeStatus(id, false);
    }

    @Transactional
    public AlarmView resolve(String id) {
        return changeStatus(id, true);
    }

    private AlarmView changeStatus(String id, boolean resolve) {
        String tenantId = currentUser.tenantId();
        AlarmEvent alarm = alarms.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "报警不存在"));
        String actor = currentUser.username();
        Instant now = Instant.now();
        if (resolve) {
            alarm.resolve(actor, now);
        } else {
            alarm.acknowledge(actor, now);
        }
        AlarmEvent saved = alarms.save(alarm);
        Vehicle vehicle = vehicles.findByIdAndTenantId(saved.getVehicleId(), tenantId).orElse(null);
        auditLogs.save(new AuditLog(
                UUID.randomUUID().toString(),
                tenantId,
                actor,
                resolve ? "ALARM_RESOLVE" : "ALARM_ACKNOWLEDGE",
                "ALARM",
                saved.getId(),
                "报警状态变更为 " + saved.getStatus(),
                now
        ));
        return toView(saved, vehicle);
    }

    private AlarmView toView(AlarmEvent alarm, Vehicle vehicle) {
        return new AlarmView(
                alarm.getId(),
                alarm.getVehicleId(),
                vehicle == null ? "未知车辆" : vehicle.getPlateNo(),
                vehicle == null ? "未知车辆" : vehicle.getVehicleName(),
                alarm.getAlarmType(),
                alarm.getLevel(),
                alarm.getStatus(),
                alarm.getSummary(),
                alarm.getOccurredAt(),
                alarm.getAssignee(),
                alarm.getHandledAt()
        );
    }
}

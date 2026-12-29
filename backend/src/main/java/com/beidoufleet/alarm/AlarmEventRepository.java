package com.beidoufleet.alarm;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface AlarmEventRepository extends JpaRepository<AlarmEvent, String> {

    List<AlarmEvent> findTop50ByTenantIdOrderByOccurredAtDesc(String tenantId);

    List<AlarmEvent> findTop200ByTenantIdOrderByOccurredAtDesc(String tenantId);

    Optional<AlarmEvent> findByIdAndTenantId(String id, String tenantId);

    long countByTenantIdAndStatusNot(String tenantId, AlarmStatus status);

    long countByTenantId(String tenantId);

    long countByTenantIdAndLevelAndStatusNot(String tenantId, AlarmLevel level, AlarmStatus status);

    List<AlarmEvent> findAllByTenantIdAndOccurredAtAfterOrderByOccurredAt(String tenantId, Instant since);

    boolean existsByTenantIdAndVehicleIdAndStatusNot(String tenantId, String vehicleId, AlarmStatus status);

    boolean existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
            String tenantId,
            String vehicleId,
            AlarmType alarmType,
            AlarmStatus status
    );
}

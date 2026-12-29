package com.beidoufleet.fleet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, String> {

    List<Vehicle> findAllByTenantIdOrderByPlateNo(String tenantId);

    Optional<Vehicle> findByIdAndTenantId(String id, String tenantId);

    Optional<Vehicle> findByTenantIdAndTerminalId(String tenantId, String terminalId);

    List<Vehicle> findAllByTenantIdAndStatus(String tenantId, VehicleStatus status);

    List<Vehicle> findAllByStatusInAndLastSeenAtBefore(Collection<VehicleStatus> statuses, Instant cutoff);

    List<Vehicle> findAllByStatusIn(Collection<VehicleStatus> statuses);

    long countByTenantId(String tenantId);

    long countByTenantIdAndStatus(String tenantId, VehicleStatus status);
}

package com.beidoufleet.fleet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, String> {

    List<Vehicle> findAllByTenantIdOrderByPlateNo(String tenantId);

    Optional<Vehicle> findByIdAndTenantId(String id, String tenantId);

    Optional<Vehicle> findByTenantIdAndTerminalId(String tenantId, String terminalId);

    List<Vehicle> findAllByTenantIdAndStatus(String tenantId, VehicleStatus status);

    long countByTenantId(String tenantId);

    long countByTenantIdAndStatus(String tenantId, VehicleStatus status);
}

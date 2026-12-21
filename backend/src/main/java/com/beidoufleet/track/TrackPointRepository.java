package com.beidoufleet.track;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface TrackPointRepository extends JpaRepository<TrackPoint, String> {

    List<TrackPoint> findByTenantIdAndVehicleIdAndReportedAtBetweenOrderByReportedAtAscIdAsc(
            String tenantId,
            String vehicleId,
            Instant from,
            Instant to,
            Pageable pageable
    );

    long countByTenantIdAndVehicleId(String tenantId, String vehicleId);

    List<TrackPoint> findAllByTenantIdAndVehicleIdOrderByReportedAtAsc(String tenantId, String vehicleId);
}

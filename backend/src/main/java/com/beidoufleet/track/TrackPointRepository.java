package com.beidoufleet.track;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Modifying
    @Query("delete from TrackPoint point where point.reportedAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}

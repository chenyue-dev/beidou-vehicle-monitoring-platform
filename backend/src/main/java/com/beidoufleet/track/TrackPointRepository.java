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

    long countByTenantIdAndVehicleIdAndReportedAtBetween(
            String tenantId,
            String vehicleId,
            Instant from,
            Instant to
    );

    List<TrackPoint> findAllByTenantIdAndVehicleIdOrderByReportedAtAsc(String tenantId, String vehicleId);

    @Query(value = """
            SELECT ranked.id, ranked.tenant_id, ranked.vehicle_id, ranked.latitude, ranked.longitude,
                   ranked.speed_kph, ranked.direction_degrees, ranked.reported_at
            FROM (
                SELECT tp.*,
                       ROW_NUMBER() OVER (ORDER BY tp.reported_at ASC, tp.id ASC) AS rn
                FROM track_point tp
                WHERE tp.tenant_id = :tenantId
                  AND tp.vehicle_id = :vehicleId
                  AND tp.reported_at BETWEEN :fromTime AND :toTime
            ) ranked
            WHERE MOD(ranked.rn - 1, :stride) = 0
               OR ranked.rn = :total
            ORDER BY ranked.reported_at ASC, ranked.id ASC
            """, nativeQuery = true)
    List<TrackPoint> findDownsampledByTenantIdAndVehicleIdAndReportedAtBetween(
            @Param("tenantId") String tenantId,
            @Param("vehicleId") String vehicleId,
            @Param("fromTime") Instant from,
            @Param("toTime") Instant to,
            @Param("stride") int stride,
            @Param("total") long total
    );

    @Modifying
    @Query("delete from TrackPoint point where point.reportedAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}

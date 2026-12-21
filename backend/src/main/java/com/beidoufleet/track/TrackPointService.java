package com.beidoufleet.track;

import com.beidoufleet.fleet.Vehicle;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class TrackPointService {

    private final TrackPointRepository trackPoints;

    public TrackPointService(TrackPointRepository trackPoints) {
        this.trackPoints = trackPoints;
    }

    @Transactional
    public TrackPoint record(
            Vehicle vehicle,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal speedKph,
            BigDecimal directionDegrees,
            Instant reportedAt
    ) {
        return trackPoints.save(new TrackPoint(
                UUID.randomUUID().toString(),
                vehicle.getTenantId(),
                vehicle.getId(),
                latitude,
                longitude,
                speedKph,
                directionDegrees,
                reportedAt
        ));
    }

    @Transactional
    public TrackPoint record(Vehicle vehicle, Instant reportedAt, BigDecimal directionDegrees) {
        return record(
                vehicle,
                vehicle.getLatitude(),
                vehicle.getLongitude(),
                vehicle.getSpeedKph(),
                directionDegrees,
                reportedAt
        );
    }
}

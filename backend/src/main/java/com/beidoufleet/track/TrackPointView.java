package com.beidoufleet.track;

import java.math.BigDecimal;
import java.time.Instant;

public record TrackPointView(
        String id,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal speedKph,
        BigDecimal directionDegrees,
        Instant reportedAt
) {
    public static TrackPointView from(TrackPoint point) {
        return new TrackPointView(
                point.getId(),
                point.getLatitude(),
                point.getLongitude(),
                point.getSpeedKph(),
                point.getDirectionDegrees(),
                point.getReportedAt()
        );
    }
}

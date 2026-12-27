package com.beidoufleet.track;

import com.beidoufleet.fleet.VehicleView;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TrackResponse(
        VehicleView vehicle,
        Instant from,
        Instant to,
        BigDecimal distanceKm,
        int pointCount,
        boolean downsampled,
        int samplingStride,
        long rawPointCount,
        List<TrackPointView> points
) {
}

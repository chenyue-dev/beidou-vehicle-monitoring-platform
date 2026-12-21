package com.beidoufleet.protocol;

import java.time.Instant;
import java.util.List;

public record Jt808LocationReport(
        int alarmFlags,
        int statusFlags,
        double latitude,
        double longitude,
        int altitudeMeters,
        double speedKph,
        int directionDegrees,
        Instant reportedAt,
        boolean positioned,
        List<String> alarmBits
) {
}

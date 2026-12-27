package com.beidoufleet.track;

import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class TrackService {

    private static final double EARTH_RADIUS_METERS = 6_371_000d;

    private final TrackPointRepository trackPoints;
    private final VehicleRepository vehicles;
    private final Duration maxRange;
    private final int maxPoints;

    public TrackService(
            TrackPointRepository trackPoints,
            VehicleRepository vehicles,
            @Value("${app.track.max-query-range:PT24H}") Duration maxRange,
            @Value("${app.track.max-points:5000}") int maxPoints
    ) {
        this.trackPoints = trackPoints;
        this.vehicles = vehicles;
        this.maxRange = maxRange;
        this.maxPoints = maxPoints;
    }

    @Transactional(readOnly = true)
    public TrackResponse query(String tenantId, String vehicleId, Instant from, Instant to) {
        validateRange(from, to);
        Vehicle vehicle = vehicles.findByIdAndTenantId(vehicleId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "车辆不存在"));

        long rawPointCount = trackPoints.countByTenantIdAndVehicleIdAndReportedAtBetween(
                tenantId, vehicleId, from, to
        );
        boolean downsampled = rawPointCount > maxPoints;
        int samplingStride = 1;
        List<TrackPoint> points;
        if (downsampled) {
            samplingStride = (int) Math.max(
                    1d,
                    Math.ceil((rawPointCount - 1d) / Math.max(1, maxPoints - 1))
            );
            points = trackPoints.findDownsampledByTenantIdAndVehicleIdAndReportedAtBetween(
                    tenantId, vehicleId, from, to, samplingStride, rawPointCount
            );
            if (points.size() > maxPoints) {
                List<TrackPoint> trimmed = new ArrayList<>(points.subList(0, maxPoints - 1));
                trimmed.add(points.get(points.size() - 1));
                points = trimmed;
            }
        } else {
            points = trackPoints
                    .findByTenantIdAndVehicleIdAndReportedAtBetweenOrderByReportedAtAscIdAsc(
                            tenantId,
                            vehicleId,
                            from,
                            to,
                            PageRequest.of(0, maxPoints)
                    );
        }

        BigDecimal distanceKm = BigDecimal.valueOf(totalDistanceMeters(points) / 1000d)
                .setScale(3, RoundingMode.HALF_UP);
        return new TrackResponse(
                VehicleView.from(vehicle),
                from,
                to,
                distanceKm,
                points.size(),
                downsampled,
                samplingStride,
                rawPointCount,
                points.stream().map(TrackPointView::from).toList()
        );
    }

    private void validateRange(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开始时间和结束时间不能为空");
        }
        if (!from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开始时间必须早于结束时间");
        }
        if (Duration.between(from, to).compareTo(maxRange) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "单次轨迹查询最长为 " + describe(maxRange)
            );
        }
    }

    private String describe(Duration duration) {
        if (duration.toDays() > 0 && duration.minusDays(duration.toDays()).isZero()) {
            return duration.toDays() + " 天";
        }
        return duration.toHours() + " 小时";
    }

    private double totalDistanceMeters(List<TrackPoint> points) {
        double total = 0d;
        for (int index = 1; index < points.size(); index++) {
            TrackPoint previous = points.get(index - 1);
            TrackPoint current = points.get(index);
            total += distanceMeters(
                    previous.getLatitude().doubleValue(),
                    previous.getLongitude().doubleValue(),
                    current.getLatitude().doubleValue(),
                    current.getLongitude().doubleValue()
            );
        }
        return total;
    }

    private double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}

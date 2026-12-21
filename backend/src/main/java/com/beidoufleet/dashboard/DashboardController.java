package com.beidoufleet.dashboard;

import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.fleet.ServiceEdition;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.fleet.VehicleType;
import com.beidoufleet.identity.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final CurrentUser currentUser;

    public DashboardController(
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            CurrentUser currentUser
    ) {
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.currentUser = currentUser;
    }

    @GetMapping("/summary")
    public DashboardSummary summary() {
        String tenantId = currentUser.tenantId();
        List<Vehicle> fleet = vehicles.findAllByTenantIdOrderByPlateNo(tenantId);
        long online = fleet.stream()
                .filter(vehicle -> vehicle.getStatus() == VehicleStatus.ONLINE || vehicle.getStatus() == VehicleStatus.IDLE)
                .count();
        long activeAlarms = alarms.countByTenantIdAndStatusNot(tenantId, AlarmStatus.RESOLVED);
        long criticalAlarms = alarms.countByTenantIdAndLevelAndStatusNot(tenantId, AlarmLevel.CRITICAL, AlarmStatus.RESOLVED);
        long regulatedTerminals = fleet.stream()
                .filter(vehicle -> vehicle.getEdition() == ServiceEdition.REGULATED)
                .count();

        return new DashboardSummary(
                fleet.size(),
                online,
                BigDecimal.valueOf(online * 100.0 / Math.max(fleet.size(), 1)).setScale(1, RoundingMode.HALF_UP),
                activeAlarms,
                criticalAlarms,
                regulatedTerminals,
                buildTrend(tenantId),
                buildDistribution(fleet)
        );
    }

    private List<TrendPoint> buildTrend(String tenantId) {
        Instant since = Instant.now().minus(12, ChronoUnit.HOURS);
        Map<String, Long> counts = new LinkedHashMap<>();
        ZoneId zone = ZoneId.of("Asia/Shanghai");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:00").withZone(zone);
        Instant cursor = since.truncatedTo(ChronoUnit.HOURS);
        for (int i = 0; i < 13; i++) {
            counts.put(formatter.format(cursor), 0L);
            cursor = cursor.plus(1, ChronoUnit.HOURS);
        }
        alarms.findAllByTenantIdAndOccurredAtAfterOrderByOccurredAt(tenantId, since).forEach(alarm -> {
            String bucket = formatter.format(alarm.getOccurredAt());
            counts.computeIfPresent(bucket, (key, value) -> value + 1);
        });
        return counts.entrySet().stream()
                .map(entry -> new TrendPoint(entry.getKey(), entry.getValue()))
                .toList();
    }

    private List<DistributionPoint> buildDistribution(List<Vehicle> fleet) {
        Map<VehicleType, Long> distribution = new EnumMap<>(VehicleType.class);
        Arrays.stream(VehicleType.values()).forEach(type -> distribution.put(type, 0L));
        fleet.forEach(vehicle -> distribution.computeIfPresent(vehicle.getVehicleType(), (type, value) -> value + 1));
        List<DistributionPoint> result = new ArrayList<>();
        distribution.forEach((type, value) -> {
            if (value > 0) {
                result.add(new DistributionPoint(type, value));
            }
        });
        return result;
    }

    public record DashboardSummary(
            long totalVehicles,
            long onlineVehicles,
            BigDecimal onlineRate,
            long activeAlarms,
            long criticalAlarms,
            long regulatedTerminals,
            List<TrendPoint> alarmTrend,
            List<DistributionPoint> vehicleDistribution
    ) {
    }

    public record TrendPoint(String hour, long count) {
    }

    public record DistributionPoint(VehicleType type, long count) {
    }
}

package com.beidoufleet.fleet;

import java.math.BigDecimal;
import java.time.Instant;

public record VehicleView(
        String id,
        String plateNo,
        String vehicleName,
        VehicleType vehicleType,
        String terminalId,
        ServiceEdition edition,
        VehicleStatus status,
        String driverName,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal speedKph,
        Instant lastSeenAt,
        RiskLevel riskLevel,
        boolean online
) {
    public static VehicleView from(Vehicle vehicle) {
        return new VehicleView(
                vehicle.getId(),
                vehicle.getPlateNo(),
                vehicle.getVehicleName(),
                vehicle.getVehicleType(),
                vehicle.getTerminalId(),
                vehicle.getEdition(),
                vehicle.getStatus(),
                vehicle.getDriverName(),
                vehicle.getLatitude(),
                vehicle.getLongitude(),
                vehicle.getSpeedKph(),
                vehicle.getLastSeenAt(),
                vehicle.getRiskLevel(),
                vehicle.getStatus() == VehicleStatus.ONLINE || vehicle.getStatus() == VehicleStatus.IDLE
        );
    }
}

package com.beidoufleet.alarm;

import java.time.Instant;

public record AlarmView(
        String id,
        String vehicleId,
        String vehiclePlate,
        String vehicleName,
        AlarmType type,
        AlarmLevel level,
        AlarmStatus status,
        String summary,
        Instant occurredAt,
        String assignee,
        Instant handledAt,
        AlarmSource source,
        String handlingNote
) {
}

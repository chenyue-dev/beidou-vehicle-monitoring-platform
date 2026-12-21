package com.beidoufleet.alarm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "alarm_event")
public class AlarmEvent {

    @Id
    private String id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "vehicle_id", nullable = false)
    private String vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "alarm_type", nullable = false)
    private AlarmType alarmType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlarmLevel level;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlarmStatus status;

    @Column(nullable = false)
    private String summary;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column
    private String assignee;

    @Column(name = "handled_at")
    private Instant handledAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AlarmEvent() {
    }

    public AlarmEvent(
            String id,
            String tenantId,
            String vehicleId,
            AlarmType alarmType,
            AlarmLevel level,
            AlarmStatus status,
            String summary,
            Instant occurredAt,
            String assignee,
            Instant handledAt,
            Instant createdAt
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.vehicleId = vehicleId;
        this.alarmType = alarmType;
        this.level = level;
        this.status = status;
        this.summary = summary;
        this.occurredAt = occurredAt;
        this.assignee = assignee;
        this.handledAt = handledAt;
        this.createdAt = createdAt;
    }

    public void acknowledge(String assignee, Instant at) {
        if (status == AlarmStatus.RESOLVED) {
            return;
        }
        this.status = AlarmStatus.ACKNOWLEDGED;
        this.assignee = assignee;
        this.handledAt = at;
    }

    public void resolve(String assignee, Instant at) {
        this.status = AlarmStatus.RESOLVED;
        this.assignee = assignee;
        this.handledAt = at;
    }

    public String getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public AlarmType getAlarmType() {
        return alarmType;
    }

    public AlarmLevel getLevel() {
        return level;
    }

    public AlarmStatus getStatus() {
        return status;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getAssignee() {
        return assignee;
    }

    public Instant getHandledAt() {
        return handledAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

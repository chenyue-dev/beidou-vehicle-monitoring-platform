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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlarmSource source;

    @Column(nullable = false)
    private String summary;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column
    private String assignee;

    @Column(name = "handled_at")
    private Instant handledAt;

    @Column(name = "handling_note", length = 500)
    private String handlingNote;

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
        this(
                id,
                tenantId,
                vehicleId,
                alarmType,
                level,
                status,
                AlarmSource.PLATFORM_RULE,
                summary,
                occurredAt,
                assignee,
                handledAt,
                null,
                createdAt
        );
    }

    public AlarmEvent(
            String id,
            String tenantId,
            String vehicleId,
            AlarmType alarmType,
            AlarmLevel level,
            AlarmStatus status,
            AlarmSource source,
            String summary,
            Instant occurredAt,
            String assignee,
            Instant handledAt,
            String handlingNote,
            Instant createdAt
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.vehicleId = vehicleId;
        this.alarmType = alarmType;
        this.level = level;
        this.status = status;
        this.source = source;
        this.summary = summary;
        this.occurredAt = occurredAt;
        this.assignee = assignee;
        this.handledAt = handledAt;
        this.handlingNote = handlingNote;
        this.createdAt = createdAt;
    }

    public void acknowledge(String assignee, Instant at) {
        acknowledge(assignee, at, null);
    }

    public void acknowledge(String assignee, Instant at, String note) {
        if (status == AlarmStatus.RESOLVED) {
            return;
        }
        this.status = AlarmStatus.ACKNOWLEDGED;
        this.assignee = assignee;
        this.handledAt = at;
        applyNote(note);
    }

    public void resolve(String assignee, Instant at) {
        resolve(assignee, at, null);
    }

    public void resolve(String assignee, Instant at, String note) {
        this.status = AlarmStatus.RESOLVED;
        this.assignee = assignee;
        this.handledAt = at;
        applyNote(note);
    }

    private void applyNote(String note) {
        if (note == null) {
            return;
        }
        String trimmed = note.trim();
        if (!trimmed.isEmpty()) {
            this.handlingNote = trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
        }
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

    public AlarmSource getSource() {
        return source;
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

    public String getHandlingNote() {
        return handlingNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

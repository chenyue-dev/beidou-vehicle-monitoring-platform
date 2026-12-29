package com.beidoufleet.alarm;

import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.protocol.Jt808LocationReport;
import com.beidoufleet.stream.FleetEventService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Converts the alarm bits carried by JT/T 808 0x0200 reports into platform
 * alarm tickets. Several bits may describe one platform alarm type; those
 * bits are grouped so a single terminal report produces one ticket per type.
 */
@Service
public class TerminalAlarmService {

    private final AlarmEventRepository alarms;
    private final FleetEventService events;

    public TerminalAlarmService(AlarmEventRepository alarms, FleetEventService events) {
        this.alarms = alarms;
        this.events = events;
    }

    public int evaluate(Vehicle vehicle, Jt808LocationReport report, Instant reportedAt) {
        if (report.alarmBits() == null || report.alarmBits().isEmpty()) {
            return 0;
        }
        Map<AlarmType, Group> groups = new LinkedHashMap<>();
        for (String bit : report.alarmBits()) {
            Mapped mapped = map(bit);
            groups.computeIfAbsent(mapped.type(), type -> new Group(mapped.level()))
                    .add(bit, mapped.level());
        }
        int created = 0;
        for (Map.Entry<AlarmType, Group> entry : groups.entrySet()) {
            AlarmType type = entry.getKey();
            Group group = entry.getValue();
            if (alarms.existsByTenantIdAndVehicleIdAndAlarmTypeAndStatusNot(
                    vehicle.getTenantId(),
                    vehicle.getId(),
                    type,
                    AlarmStatus.RESOLVED
            )) {
                continue;
            }
            if (group.level() == AlarmLevel.CRITICAL || group.level() == AlarmLevel.HIGH) {
                vehicle.raiseRisk(RiskLevel.HIGH);
            } else {
                vehicle.raiseRisk(RiskLevel.WATCH);
            }
            AlarmEvent saved = alarms.save(new AlarmEvent(
                    UUID.randomUUID().toString(),
                    vehicle.getTenantId(),
                    vehicle.getId(),
                    type,
                    group.level(),
                    AlarmStatus.OPEN,
                    AlarmSource.TERMINAL_REPORT,
                    "终端主动上报：" + String.join("、", group.labels()),
                    reportedAt,
                    null,
                    null,
                    null,
                    Instant.now()
            ));
            events.publishAlarm(vehicle.getTenantId(), saved, vehicle);
            created++;
        }
        return created;
    }

    private Mapped map(String bit) {
        return switch (bit) {
            case "紧急报警" -> new Mapped(AlarmType.EMERGENCY_SOS, AlarmLevel.CRITICAL);
            case "超速报警" -> new Mapped(AlarmType.SPEEDING, AlarmLevel.HIGH);
            case "疲劳驾驶" -> new Mapped(AlarmType.FATIGUE, AlarmLevel.HIGH);
            case "危险预警" -> new Mapped(AlarmType.DANGER_WARNING, AlarmLevel.HIGH);
            case "运输行业规定报警" -> new Mapped(AlarmType.DANGER_WARNING, AlarmLevel.MEDIUM);
            case "超时停车" -> new Mapped(AlarmType.PARKING_TIMEOUT, AlarmLevel.MEDIUM);
            case "区域越界" -> new Mapped(AlarmType.GEOFENCE, AlarmLevel.HIGH);
            case "路段偏离", "路线偏离" -> new Mapped(AlarmType.ROUTE_DEVIATION, AlarmLevel.HIGH);
            case "车辆被盗" -> new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.CRITICAL);
            case "非法点火", "非法位移" -> new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.HIGH);
            case "终端断电" -> new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.HIGH);
            case "无卡" -> new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.LOW);
            case "GNSS 模块故障", "GNSS 天线未接或被剪断", "主电源欠压",
                    "LCD 或显示器故障", "TTS 模块故障", "摄像头故障",
                    "车辆 VSS 故障", "车辆油量异常" ->
                    new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.MEDIUM);
            default -> new Mapped(AlarmType.DEVICE_FAULT, AlarmLevel.MEDIUM);
        };
    }

    private record Mapped(AlarmType type, AlarmLevel level) {
    }

    private static final class Group {
        private AlarmLevel level;
        private final List<String> labels = new ArrayList<>();

        private Group(AlarmLevel level) {
            this.level = level;
        }

        private void add(String label, AlarmLevel candidate) {
            labels.add(label);
            if (candidate.ordinal() < level.ordinal()) {
                level = candidate;
            }
        }

        private AlarmLevel level() {
            return level;
        }

        private List<String> labels() {
            return labels;
        }
    }
}

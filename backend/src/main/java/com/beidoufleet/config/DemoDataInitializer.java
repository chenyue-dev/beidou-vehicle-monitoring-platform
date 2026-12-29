package com.beidoufleet.config;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.alarm.AlarmType;
import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.ServiceEdition;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.fleet.VehicleType;
import com.beidoufleet.identity.UserAccount;
import com.beidoufleet.identity.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Component
public class DemoDataInitializer implements ApplicationRunner {

    private final UserAccountRepository users;
    private final VehicleRepository vehicles;
    private final AlarmEventRepository alarms;
    private final PasswordEncoder passwordEncoder;
    private final String tenantId;

    public DemoDataInitializer(
            UserAccountRepository users,
            VehicleRepository vehicles,
            AlarmEventRepository alarms,
            PasswordEncoder passwordEncoder,
            @Value("${app.demo.tenant-id}") String tenantId
    ) {
        this.users = users;
        this.vehicles = vehicles;
        this.alarms = alarms;
        this.passwordEncoder = passwordEncoder;
        this.tenantId = tenantId;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedUser();
        if (vehicles.countByTenantId(tenantId) == 0) {
            seedVehicles();
            seedAlarms();
        }
    }

    private void seedUser() {
        seedUser("admin", "demo123", "平台管理员", "FLEET_ADMIN,DISPATCHER");
        seedUser("safety", "demo123", "安全员", "SAFETY_OFFICER");
    }

    private void seedUser(String username, String password, String displayName, String roles) {
        if (users.findByTenantIdAndUsername(tenantId, username).isPresent()) {
            return;
        }
        users.save(new UserAccount(
                UUID.randomUUID().toString(),
                tenantId,
                username,
                passwordEncoder.encode(password),
                displayName,
                roles,
                true,
                Instant.now()
        ));
    }

    private void seedVehicles() {
        Instant now = Instant.now();
        List<Vehicle> fleet = List.of(
                vehicle("veh-001", "沪A·Q5801", "临港环卫 01", VehicleType.SWEEPER, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "陈立", 30.9132, 121.8865, 24.2, RiskLevel.NORMAL, "013800000001"),
                vehicle("veh-002", "沪A·F2108", "消防执勤车", VehicleType.FIRE_TRUCK, ServiceEdition.PARK,
                        VehicleStatus.IDLE, "王海", 30.9001, 121.9028, 0, RiskLevel.NORMAL, "013800000002"),
                vehicle("veh-003", "场内•A-017", "智能叉车 017", VehicleType.FORKLIFT, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "刘峰", 30.9065, 121.9181, 8.2, RiskLevel.NORMAL, "013800000003"),
                vehicle("veh-004", "沪B·E7026", "高空作业车", VehicleType.ENGINEERING, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "周凯", 30.8975, 121.8842, 18.6, RiskLevel.WATCH, "013800000004"),
                vehicle("veh-005", "沪A·P0317", "园区巡逻 03", VehicleType.PATROL, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "孙宇", 30.9212, 121.9077, 16.4, RiskLevel.NORMAL, "013800000005"),
                vehicle("veh-006", "沪D·T8802", "危险品运输 02", VehicleType.DANGEROUS_GOODS, ServiceEdition.REGULATED,
                        VehicleStatus.ONLINE, "赵斌", 30.9082, 121.8731, 47.8, RiskLevel.HIGH, "013800000006"),
                vehicle("veh-007", "沪D·B6819", "通勤班车 19", VehicleType.PASSENGER_BUS, ServiceEdition.REGULATED,
                        VehicleStatus.ONLINE, "林杰", 30.9254, 121.8923, 32.1, RiskLevel.NORMAL, "013800000007"),
                vehicle("veh-008", "沪A·Q7331", "临港环卫 02", VehicleType.SWEEPER, ServiceEdition.PARK,
                        VehicleStatus.OFFLINE, "许明", 30.8822, 121.9233, 0, RiskLevel.NORMAL, "013800000008"),
                vehicle("veh-009", "沪B·E1920", "道路工程车", VehicleType.ENGINEERING, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "钱伟", 30.8931, 121.9112, 21.5, RiskLevel.NORMAL, "013800000009"),
                vehicle("veh-010", "场内•A-023", "智能叉车 023", VehicleType.FORKLIFT, ServiceEdition.PARK,
                        VehicleStatus.MAINTENANCE, "李涛", 30.9180, 121.8994, 0, RiskLevel.NORMAL, "013800000010"),
                vehicle("veh-011", "沪D·T2306", "危险品运输 06", VehicleType.DANGEROUS_GOODS, ServiceEdition.REGULATED,
                        VehicleStatus.ONLINE, "郑超", 30.9302, 121.8806, 38.7, RiskLevel.WATCH, "013800000011"),
                vehicle("veh-012", "沪A·F9902", "应急消防备勤", VehicleType.FIRE_TRUCK, ServiceEdition.PARK,
                        VehicleStatus.ONLINE, "何军", 30.9044, 121.9310, 12.0, RiskLevel.NORMAL, "013800000012")
        );
        vehicles.saveAll(fleet);
    }

    private void seedAlarms() {
        Instant now = Instant.now();
        List<AlarmEvent> events = List.of(
                alarm("alm-001", "veh-006", AlarmType.SPEEDING, AlarmLevel.CRITICAL, AlarmStatus.OPEN,
                        "车辆速度 47.8 km/h，超过危险品运输限速", now.minus(12, ChronoUnit.MINUTES), null),
                alarm("alm-002", "veh-004", AlarmType.GEOFENCE, AlarmLevel.HIGH, AlarmStatus.OPEN,
                        "车辆进入高空作业禁行区", now.minus(38, ChronoUnit.MINUTES), null),
                alarm("alm-003", "veh-007", AlarmType.FATIGUE, AlarmLevel.HIGH, AlarmStatus.ACKNOWLEDGED,
                        "连续驾驶 4 小时 06 分", now.minus(95, ChronoUnit.MINUTES), "admin"),
                alarm("alm-004", "veh-011", AlarmType.PARKING_TIMEOUT, AlarmLevel.MEDIUM, AlarmStatus.RESOLVED,
                        "危险品车辆在非指定区域停留 22 分钟", now.minus(3, ChronoUnit.HOURS), "admin"),
                alarm("alm-005", "veh-008", AlarmType.DEVICE_OFFLINE, AlarmLevel.MEDIUM, AlarmStatus.OPEN,
                        "车载终端离线超过 10 分钟", now.minus(4, ChronoUnit.HOURS), null),
                alarm("alm-006", "veh-001", AlarmType.GEOFENCE, AlarmLevel.LOW, AlarmStatus.RESOLVED,
                        "车辆驶出作业路线 180 米", now.minus(6, ChronoUnit.HOURS), "admin"),
                alarm("alm-007", "veh-003", AlarmType.SPEEDING, AlarmLevel.MEDIUM, AlarmStatus.RESOLVED,
                        "场内叉车速度超过 12 km/h", now.minus(8, ChronoUnit.HOURS), "admin"),
                alarm("alm-008", "veh-005", AlarmType.PARKING_TIMEOUT, AlarmLevel.LOW, AlarmStatus.RESOLVED,
                        "巡逻车异常停留 18 分钟", now.minus(11, ChronoUnit.HOURS), "admin")
        );
        alarms.saveAll(events);
    }

    private Vehicle vehicle(
            String id,
            String plate,
            String name,
            VehicleType type,
            ServiceEdition edition,
            VehicleStatus status,
            String driver,
            double latitude,
            double longitude,
            double speed,
            RiskLevel risk,
            String terminalId
    ) {
        return new Vehicle(
                id,
                tenantId,
                plate,
                name,
                type,
                edition,
                status,
                driver,
                BigDecimal.valueOf(latitude),
                BigDecimal.valueOf(longitude),
                BigDecimal.valueOf(speed),
                Instant.now(),
                risk,
                terminalId,
                Instant.now()
        );
    }

    private AlarmEvent alarm(
            String id,
            String vehicleId,
            AlarmType type,
            AlarmLevel level,
            AlarmStatus status,
            String summary,
            Instant occurredAt,
            String assignee
    ) {
        return new AlarmEvent(
                id,
                tenantId,
                vehicleId,
                type,
                level,
                status,
                summary,
                occurredAt,
                assignee,
                status == AlarmStatus.OPEN ? null : occurredAt.plus(8, ChronoUnit.MINUTES),
                occurredAt
        );
    }
}

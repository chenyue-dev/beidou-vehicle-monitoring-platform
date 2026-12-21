package com.beidoufleet.stream;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.alarm.AlarmType;
import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.ServiceEdition;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.fleet.VehicleType;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class FleetEventServiceTest {

    @Test
    void pushesVehicleAndAlarmEventsToMatchingTenant() throws Exception {
        SseEmitter tenantA = mock(SseEmitter.class);
        SseEmitter tenantB = mock(SseEmitter.class);
        Deque<SseEmitter> emitters = new ArrayDeque<>();
        emitters.add(tenantA);
        emitters.add(tenantB);
        FleetEventService service = new FleetEventService(emitters::removeFirst);

        service.subscribe("tenant-a");
        service.subscribe("tenant-b");
        service.publishVehicle("tenant-a", vehicle());
        service.publishAlarm("tenant-a", alarm(), vehicle());
        service.heartbeat();

        verify(tenantA, times(4)).send(any(SseEventBuilder.class));
        verify(tenantB, times(2)).send(any(SseEventBuilder.class));
        assertThat(service.clientCount()).isEqualTo(2);
    }

    private Vehicle vehicle() {
        return new Vehicle(
                "veh-test",
                "tenant-a",
                "沪A·TEST",
                "测试车辆",
                VehicleType.PATROL,
                ServiceEdition.PARK,
                VehicleStatus.ONLINE,
                "测试员",
                BigDecimal.valueOf(30.91),
                BigDecimal.valueOf(121.88),
                BigDecimal.valueOf(32.4),
                Instant.now(),
                RiskLevel.NORMAL,
                "terminal-test",
                Instant.now()
        );
    }

    private AlarmEvent alarm() {
        return new AlarmEvent(
                "alarm-test",
                "tenant-a",
                "veh-test",
                AlarmType.SPEEDING,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "测试超速告警",
                Instant.now(),
                null,
                null,
                Instant.now()
        );
    }
}

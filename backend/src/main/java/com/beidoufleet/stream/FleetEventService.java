package com.beidoufleet.stream;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmView;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
public class FleetEventService {

    private static final Duration EMITTER_TIMEOUT = Duration.ofMinutes(30);

    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final Supplier<SseEmitter> emitterFactory;

    @Autowired
    public FleetEventService() {
        this(() -> new SseEmitter(EMITTER_TIMEOUT.toMillis()));
    }

    FleetEventService(Supplier<SseEmitter> emitterFactory) {
        this.emitterFactory = emitterFactory;
    }

    public SseEmitter subscribe(String tenantId) {
        String clientId = UUID.randomUUID().toString();
        SseEmitter emitter = emitterFactory.get();
        Client client = new Client(clientId, tenantId, emitter);
        clients.put(clientId, client);
        emitter.onCompletion(() -> remove(client));
        emitter.onTimeout(() -> {
            remove(client);
            emitter.complete();
        });
        emitter.onError(error -> remove(client));
        send(client, "connected", Map.of("connectedAt", Instant.now()));
        return emitter;
    }

    public void publishVehicle(String tenantId, Vehicle vehicle) {
        publish(tenantId, "vehicle-position", VehicleView.from(vehicle));
    }

    public void publishAlarm(String tenantId, AlarmEvent alarm, Vehicle vehicle) {
        publish(tenantId, "alarm-created", new AlarmView(
                alarm.getId(),
                alarm.getVehicleId(),
                vehicle.getPlateNo(),
                vehicle.getVehicleName(),
                alarm.getAlarmType(),
                alarm.getLevel(),
                alarm.getStatus(),
                alarm.getSummary(),
                alarm.getOccurredAt(),
                alarm.getAssignee(),
                alarm.getHandledAt(),
                alarm.getSource(),
                alarm.getHandlingNote()
        ));
    }

    @Scheduled(fixedDelayString = "${app.stream.heartbeat-interval-ms:15000}")
    public void heartbeat() {
        Map<String, Object> payload = Map.of("at", Instant.now());
        clients.values().forEach(client -> send(client, "heartbeat", payload));
    }

    int clientCount() {
        return clients.size();
    }

    private void publish(String tenantId, String eventName, Object payload) {
        clients.values().stream()
                .filter(client -> client.tenantId().equals(tenantId))
                .forEach(client -> send(client, eventName, payload));
    }

    private void send(Client client, String eventName, Object payload) {
        synchronized (client) {
            if (!clients.containsKey(client.id())) {
                return;
            }
            try {
                client.emitter().send(SseEmitter.event()
                        .id(UUID.randomUUID().toString())
                        .name(eventName)
                        .data(payload, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException exception) {
                remove(client);
                client.emitter().completeWithError(exception);
            }
        }
    }

    private void remove(Client client) {
        clients.remove(client.id(), client);
    }

    private record Client(String id, String tenantId, SseEmitter emitter) {
    }
}

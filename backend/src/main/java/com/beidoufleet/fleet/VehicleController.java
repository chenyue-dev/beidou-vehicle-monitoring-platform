package com.beidoufleet.fleet;

import com.beidoufleet.alarm.AuditLog;
import com.beidoufleet.alarm.AuditLogRepository;
import com.beidoufleet.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.time.Instant;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleRepository vehicles;
    private final AuditLogRepository auditLogs;
    private final CurrentUser currentUser;

    public VehicleController(
            VehicleRepository vehicles,
            AuditLogRepository auditLogs,
            CurrentUser currentUser
    ) {
        this.vehicles = vehicles;
        this.auditLogs = auditLogs;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<VehicleView> list(
            @RequestParam(required = false) VehicleType type,
            @RequestParam(required = false) VehicleStatus status
    ) {
        return vehicles.findAllByTenantIdOrderByPlateNo(currentUser.tenantId()).stream()
                .filter(vehicle -> type == null || vehicle.getVehicleType() == type)
                .filter(vehicle -> status == null || vehicle.getStatus() == status)
                .map(VehicleView::from)
                .toList();
    }

    @GetMapping("/{id}")
    public VehicleView detail(@PathVariable String id) {
        return vehicles.findByIdAndTenantId(id, currentUser.tenantId())
                .map(VehicleView::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "车辆不存在"));
    }

    @PatchMapping("/{id}/terminal")
    @PreAuthorize("hasRole('FLEET_ADMIN')")
    @Transactional
    public VehicleView bindTerminal(
            @PathVariable String id,
            @RequestBody TerminalBindingRequest request
    ) {
        String tenantId = currentUser.tenantId();
        Vehicle vehicle = vehicles.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "车辆不存在"));
        String terminalId = request.terminalId() == null
                ? ""
                : request.terminalId().trim().toUpperCase(Locale.ROOT);
        if (!terminalId.isEmpty()) {
            if (!terminalId.matches("[0-9A-F]{12}")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "北斗终端号必须为 12 位十六进制"
                );
            }
            vehicles.findByTenantIdAndTerminalId(tenantId, terminalId)
                    .filter(existing -> !existing.getId().equals(vehicle.getId()))
                    .ifPresent(existing -> {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "该终端已绑定其他车辆"
                        );
                    });
        }
        String previousTerminal = vehicle.getTerminalId();
        String nextTerminal = terminalId.isEmpty() ? null : terminalId;
        vehicle.bindTerminal(nextTerminal);
        Vehicle saved = vehicles.save(vehicle);
        auditLogs.save(new AuditLog(
                UUID.randomUUID().toString(),
                tenantId,
                currentUser.username(),
                nextTerminal == null ? "TERMINAL_UNBIND" : "TERMINAL_BIND",
                "VEHICLE",
                saved.getId(),
                "终端 " + (previousTerminal == null ? "未绑定" : previousTerminal)
                        + " -> " + (nextTerminal == null ? "未绑定" : nextTerminal),
                Instant.now()
        ));
        return VehicleView.from(saved);
    }

    public record TerminalBindingRequest(String terminalId) {
    }
}

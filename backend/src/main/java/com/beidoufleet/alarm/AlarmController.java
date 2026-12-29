package com.beidoufleet.alarm;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/alarms")
public class AlarmController {

    private final AlarmService alarmService;

    public AlarmController(AlarmService alarmService) {
        this.alarmService = alarmService;
    }

    @GetMapping
    public List<AlarmView> latest() {
        return alarmService.latest();
    }

    @PostMapping("/{id}/acknowledge")
    @PreAuthorize("hasAnyRole('FLEET_ADMIN','DISPATCHER','SAFETY_OFFICER')")
    public AlarmView acknowledge(
            @PathVariable String id,
            @RequestBody(required = false) AlarmActionRequest request
    ) {
        return alarmService.acknowledge(id, request == null ? null : request.note());
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('FLEET_ADMIN','DISPATCHER','SAFETY_OFFICER')")
    public AlarmView resolve(
            @PathVariable String id,
            @RequestBody(required = false) AlarmActionRequest request
    ) {
        return alarmService.resolve(id, request == null ? null : request.note());
    }

    public record AlarmActionRequest(String note) {
    }
}

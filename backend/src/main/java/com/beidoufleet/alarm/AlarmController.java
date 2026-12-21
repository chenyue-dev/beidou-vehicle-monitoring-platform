package com.beidoufleet.alarm;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
    @PreAuthorize("hasAnyRole('FLEET_ADMIN','DISPATCHER')")
    public AlarmView acknowledge(@PathVariable String id) {
        return alarmService.acknowledge(id);
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('FLEET_ADMIN','DISPATCHER')")
    public AlarmView resolve(@PathVariable String id) {
        return alarmService.resolve(id);
    }
}

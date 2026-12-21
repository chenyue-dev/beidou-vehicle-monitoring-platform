package com.beidoufleet.stream;

import com.beidoufleet.identity.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/stream")
public class FleetStreamController {

    private final FleetEventService eventService;
    private final CurrentUser currentUser;

    public FleetStreamController(FleetEventService eventService, CurrentUser currentUser) {
        this.eventService = eventService;
        this.currentUser = currentUser;
    }

    @GetMapping(value = "/fleet", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter fleet() {
        return eventService.subscribe(currentUser.tenantId());
    }
}

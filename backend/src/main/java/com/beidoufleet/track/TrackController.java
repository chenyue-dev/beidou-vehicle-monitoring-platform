package com.beidoufleet.track;

import com.beidoufleet.identity.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/vehicles")
public class TrackController {

    private final TrackService trackService;
    private final CurrentUser currentUser;

    public TrackController(TrackService trackService, CurrentUser currentUser) {
        this.trackService = trackService;
        this.currentUser = currentUser;
    }

    @GetMapping("/{id}/track")
    public TrackResponse track(
            @PathVariable String id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return trackService.query(currentUser.tenantId(), id, from, to);
    }
}

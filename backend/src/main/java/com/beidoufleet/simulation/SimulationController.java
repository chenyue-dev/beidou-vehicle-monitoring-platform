package com.beidoufleet.simulation;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Map;

@RestController
@RequestMapping("/api/simulation")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    @PostMapping("/tick")
    @PreAuthorize("hasRole('FLEET_ADMIN')")
    public Map<String, String> tick() {
        simulationService.tick();
        return Map.of("status", "OK", "message", "车辆位置已更新");
    }
}

package com.beidoufleet.fleet;

import com.beidoufleet.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleRepository vehicles;
    private final CurrentUser currentUser;

    public VehicleController(VehicleRepository vehicles, CurrentUser currentUser) {
        this.vehicles = vehicles;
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
}

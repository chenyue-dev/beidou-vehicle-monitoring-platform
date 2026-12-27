package com.beidoufleet.simulation;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DemoRouteRegistryTest {

    private final DemoRouteRegistry registry = new DemoRouteRegistry();

    @Test
    void assignmentsCoverTheSeededDemoFleetAndAllRoutesAreLoops() {
        assertThat(registry.assignedVehicleIds()).containsExactlyInAnyOrder(
                "veh-001", "veh-002", "veh-003", "veh-004", "veh-005", "veh-006",
                "veh-007", "veh-008", "veh-009", "veh-010", "veh-011", "veh-012"
        );
        assertThat(registry.routes())
                .hasSize(3)
                .allSatisfy(route -> {
                    assertThat(route.loop()).isTrue();
                    assertThat(route.coordinates().size()).isGreaterThan(20);
                    assertThat(route.lengthMeters()).isGreaterThan(1_000d);
                });
        for (String vehicleId : registry.assignedVehicleIds()) {
            DemoRouteRegistry.Assignment assignment = registry.assignmentFor(vehicleId).orElseThrow();
            assertThat(registry.routes()).anySatisfy(route -> assertThat(route.id()).isEqualTo(assignment.routeId()));
        }
    }

    @Test
    void geofenceEngineeringRouteStartsInsideTheGeofence() {
        DemoRouteRegistry.RoutePosition position = registry.positionFor("veh-004", 0);

        assertThat(position.latitude()).isBetween(30.895, 30.900);
        assertThat(position.longitude()).isBetween(121.880, 121.888);
    }

    @Test
    void routePositionMovesAlongTheRoadGeometry() {
        DemoRouteRegistry.RoutePosition start = registry.positionFor("veh-001", 0);
        DemoRouteRegistry.RoutePosition later = registry.positionFor("veh-001", 120);

        assertThat(later.latitude()).isNotEqualTo(start.latitude());
        assertThat(later.longitude()).isNotEqualTo(start.longitude());
        assertThat(registry.distanceToRouteMeters("veh-001", later.latitude(), later.longitude()))
                .isLessThan(1d);
    }

    @Test
    void backendResourceMatchesTheCanonicalFrontendRouteFile() throws Exception {
        Path current = Path.of("").toAbsolutePath();
        Path frontendRoutes = null;
        for (int depth = 0; depth < 5 && current != null; depth++) {
            Path candidate = current.resolve("frontend/src/demo/routes.json");
            if (Files.isRegularFile(candidate)) {
                frontendRoutes = candidate;
                break;
            }
            current = current.getParent();
        }
        assertThat(frontendRoutes).as("frontend/src/demo/routes.json").isNotNull();

        ObjectMapper mapper = new ObjectMapper();
        try (InputStream backendStream = getClass().getClassLoader().getResourceAsStream("demo-routes.json")) {
            assertThat(backendStream).isNotNull();
            assertThat(mapper.readTree(backendStream))
                    .isEqualTo(mapper.readTree(Files.readString(frontendRoutes)));
        }
    }
}

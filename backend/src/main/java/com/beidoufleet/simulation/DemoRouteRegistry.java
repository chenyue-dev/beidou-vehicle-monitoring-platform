package com.beidoufleet.simulation;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Loads the road-following demo routes shared with the browser demo.
 * The resource is a copy of frontend/src/demo/routes.json; a test keeps both in sync.
 */
@Component
public class DemoRouteRegistry {

    private static final double EARTH_RADIUS_METERS = 6_371_000d;

    private final Map<String, Route> routes;
    private final Map<String, Assignment> assignments;

    public DemoRouteRegistry() {
        JsonNode root = loadRouteData();
        Map<String, Route> loadedRoutes = new LinkedHashMap<>();
        for (int index = 0; index < root.path("routes").size(); index++) {
            JsonNode routeNode = root.path("routes").get(index);
            String id = routeNode.path("id").asText();
            String name = routeNode.path("name").asText();
            boolean loop = routeNode.path("loop").asBoolean(true);
            List<double[]> coordinates = new ArrayList<>();
            for (int pointIndex = 0; pointIndex < routeNode.path("coordinates").size(); pointIndex++) {
                JsonNode coordinate = routeNode.path("coordinates").get(pointIndex);
                coordinates.add(new double[] {
                        coordinate.get(1).asDouble(),
                        coordinate.get(0).asDouble()
                });
            }
            loadedRoutes.put(id, buildRoute(id, name, loop, coordinates));
        }
        Map<String, Assignment> loadedAssignments = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : root.path("vehicles").properties()) {
            JsonNode assignmentNode = entry.getValue();
            loadedAssignments.put(entry.getKey(), new Assignment(
                    assignmentNode.path("routeId").asText(),
                    assignmentNode.path("startFraction").asDouble(),
                    assignmentNode.path("speedKph").asDouble()
            ));
        }
        this.routes = Map.copyOf(loadedRoutes);
        this.assignments = Map.copyOf(loadedAssignments);
    }

    private JsonNode loadRouteData() {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("demo-routes.json")) {
            if (input == null) {
                throw new IllegalStateException("Missing classpath resource demo-routes.json");
            }
            return new ObjectMapper().readTree(input);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read demo-routes.json", exception);
        }
    }

    private Route buildRoute(String id, String name, boolean loop, List<double[]> coordinates) {
        List<Segment> segments = new ArrayList<>();
        double cumulative = 0d;
        int segmentCount = loop ? coordinates.size() : coordinates.size() - 1;
        for (int index = 0; index < segmentCount; index++) {
            double[] start = coordinates.get(index);
            double[] end = coordinates.get((index + 1) % coordinates.size());
            double length = distanceMeters(start[0], start[1], end[0], end[1]);
            cumulative += length;
            segments.add(new Segment(
                    start[0], start[1], end[0], end[1],
                    length, cumulative,
                    bearingDegrees(start[0], start[1], end[0], end[1])
            ));
        }
        return new Route(id, name, loop, List.copyOf(coordinates), List.copyOf(segments), cumulative);
    }

    public Collection<Route> routes() {
        return routes.values();
    }

    public Set<String> assignedVehicleIds() {
        return assignments.keySet();
    }

    public Optional<Assignment> assignmentFor(String vehicleId) {
        return Optional.ofNullable(assignments.get(vehicleId));
    }

    public RoutePosition positionFor(String vehicleId, double elapsedSeconds) {
        Assignment assignment = assignments.get(vehicleId);
        if (assignment == null) {
            throw new IllegalArgumentException("No demo route assignment for vehicle " + vehicleId);
        }
        Route route = routes.get(assignment.routeId());
        if (route == null) {
            throw new IllegalStateException("Missing demo route " + assignment.routeId());
        }
        double distance = assignment.startFraction() * route.lengthMeters()
                + elapsedSeconds * assignment.speedKph() / 3.6d;
        return positionOnRoute(route, distance);
    }

    public RoutePosition positionOnRoute(Route route, double distanceMeters) {
        if (route.segments().isEmpty()) {
            throw new IllegalStateException("Demo route has no segments: " + route.id());
        }
        double normalized;
        if (route.loop()) {
            normalized = ((distanceMeters % route.lengthMeters()) + route.lengthMeters()) % route.lengthMeters();
        } else {
            normalized = Math.min(Math.max(distanceMeters, 0d), route.lengthMeters());
        }
        int low = 0;
        int high = route.segments().size() - 1;
        while (low < high) {
            int middle = (low + high) / 2;
            if (route.segments().get(middle).cumulativeEnd() >= normalized) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        Segment segment = route.segments().get(low);
        double segmentStart = segment.cumulativeEnd() - segment.lengthMeters();
        double ratio = segment.lengthMeters() == 0d
                ? 0d
                : (normalized - segmentStart) / segment.lengthMeters();
        double latitude = segment.startLatitude() + (segment.endLatitude() - segment.startLatitude()) * ratio;
        double longitude = segment.startLongitude() + (segment.endLongitude() - segment.startLongitude()) * ratio;
        return new RoutePosition(latitude, longitude, segment.directionDegrees());
    }

    public double distanceToRouteMeters(String vehicleId, double latitude, double longitude) {
        Assignment assignment = assignments.get(vehicleId);
        if (assignment == null) {
            return Double.POSITIVE_INFINITY;
        }
        Route route = routes.get(assignment.routeId());
        double cosLat = Math.cos(Math.toRadians(latitude));
        double best = Double.POSITIVE_INFINITY;
        for (Segment segment : route.segments()) {
            double ax = (segment.startLongitude() - longitude) * 111_320d * cosLat;
            double ay = (segment.startLatitude() - latitude) * 110_540d;
            double bx = (segment.endLongitude() - longitude) * 111_320d * cosLat;
            double by = (segment.endLatitude() - latitude) * 110_540d;
            double dx = bx - ax;
            double dy = by - ay;
            double ratio = dx == 0d && dy == 0d
                    ? 0d
                    : Math.min(1d, Math.max(0d, -(ax * dx + ay * dy) / (dx * dx + dy * dy)));
            best = Math.min(best, Math.hypot(ax + dx * ratio, ay + dy * ratio));
        }
        return best;
    }

    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLng = Math.toRadians(lng2 - lng1);
        double value = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        return EARTH_RADIUS_METERS * 2d * Math.atan2(Math.sqrt(value), Math.sqrt(1 - value));
    }

    private double bearingDegrees(double startLat, double startLng, double endLat, double endLng) {
        double startLatRad = Math.toRadians(startLat);
        double endLatRad = Math.toRadians(endLat);
        double deltaLng = Math.toRadians(endLng - startLng);
        double y = Math.sin(deltaLng) * Math.cos(endLatRad);
        double x = Math.cos(startLatRad) * Math.sin(endLatRad)
                - Math.sin(startLatRad) * Math.cos(endLatRad) * Math.cos(deltaLng);
        return (Math.toDegrees(Math.atan2(y, x)) + 360d) % 360d;
    }

    public record Segment(
            double startLatitude,
            double startLongitude,
            double endLatitude,
            double endLongitude,
            double lengthMeters,
            double cumulativeEnd,
            double directionDegrees
    ) {
    }

    public record Route(
            String id,
            String name,
            boolean loop,
            List<double[]> coordinates,
            List<Segment> segments,
            double lengthMeters
    ) {
    }

    public record Assignment(String routeId, double startFraction, double speedKph) {
    }

    public record RoutePosition(double latitude, double longitude, double directionDegrees) {
    }
}

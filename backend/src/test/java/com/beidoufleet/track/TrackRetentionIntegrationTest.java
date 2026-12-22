package com.beidoufleet.track;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:track-retention-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.track.retention=PT1H",
        "app.track.cleanup-initial-delay-ms=3600000",
        "app.alarm.offline-initial-delay-ms=3600000"
})
@Transactional
class TrackRetentionIntegrationTest {

    @Autowired
    private TrackPointRepository trackPoints;

    @Autowired
    private TrackRetentionService retentionService;

    @Test
    void removesOnlyPointsOlderThanRetentionWindow() {
        Instant now = Instant.now();
        trackPoints.save(point(now.minus(3, ChronoUnit.HOURS)));
        trackPoints.save(point(now.minus(30, ChronoUnit.MINUTES)));
        trackPoints.flush();

        retentionService.purgeExpired();

        List<TrackPoint> remaining = trackPoints
                .findAllByTenantIdAndVehicleIdOrderByReportedAtAsc("demo-park", "veh-001");
        assertThat(remaining).hasSize(1);
        assertThat(remaining.getFirst().getReportedAt())
                .isAfter(now.minus(1, ChronoUnit.HOURS));
    }

    private TrackPoint point(Instant reportedAt) {
        return new TrackPoint(
                UUID.randomUUID().toString(),
                "demo-park",
                "veh-001",
                BigDecimal.valueOf(30.91),
                BigDecimal.valueOf(121.88),
                BigDecimal.TEN,
                BigDecimal.valueOf(90),
                reportedAt
        );
    }
}

package com.beidoufleet.track;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class TrackRetentionService {

    private static final Logger log = LoggerFactory.getLogger(TrackRetentionService.class);

    private final TrackPointRepository trackPoints;
    private final Duration retention;

    public TrackRetentionService(
            TrackPointRepository trackPoints,
            @Value("${app.track.retention:P7D}") Duration retention
    ) {
        this.trackPoints = trackPoints;
        this.retention = retention;
    }

    @Scheduled(
            fixedDelayString = "${app.track.cleanup-interval-ms:3600000}",
            initialDelayString = "${app.track.cleanup-initial-delay-ms:300000}"
    )
    @Transactional
    public void purgeExpired() {
        int removed = trackPoints.deleteOlderThan(Instant.now().minus(retention));
        if (removed > 0) {
            log.info("Removed {} expired track points older than {}", removed, retention);
        }
    }
}

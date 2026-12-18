package ro.nightsafe.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.nightsafe.repository.PunctGpsRepository;

import java.time.LocalDateTime;

/**
 * Privacy: GPS points of trips that ended long ago are deleted every night.
 * The trip summary (start, arrival, status) is kept.
 */
@Service
public class DataRetentionService {

    private static final Logger log = LoggerFactory.getLogger(DataRetentionService.class);

    private final PunctGpsRepository puncte;

    @Value("${nightsafe.privacy.gps-retention-days:30}")
    private long retentionDays;

    public DataRetentionService(PunctGpsRepository puncte) {
        this.puncte = puncte;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void deleteOldPositions() {
        long deleted = puncte.deleteBySesiuneOraRealaSosireBefore(LocalDateTime.now().minusDays(retentionDays));
        if (deleted > 0) {
            log.info("Deleted {} GPS points older than {} days", deleted, retentionDays);
        }
    }
}

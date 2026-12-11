package com.taskforge.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.*;

@Component
public class StuckJobRecovery {
    private static final Logger log = LoggerFactory.getLogger(StuckJobRecovery.class);
    private final JobRepository repository;

    public StuckJobRecovery(JobRepository repository) { this.repository = repository; }

    @Scheduled(fixedDelayString = "${jobs.recovery-ms:60000}")
    public void recover() {
        int recovered = repository.recoverStuck(Instant.now().minus(Duration.ofMinutes(15)), Instant.now());
        if (recovered > 0) log.warn("Marked {} jobs FAILED after exceeding the running lease", recovered);
    }
}

package com.taskforge.job;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

public interface JobRepository extends JpaRepository<Job, UUID> {
    @Query("select j from Job j where j.status in :statuses and (j.scheduledAt is null or j.scheduledAt <= :now)")
    List<Job> findDispatchable(@Param("statuses") Collection<JobStatus> statuses, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query("update Job j set j.status = com.taskforge.job.JobStatus.RUNNING, j.attempts = j.attempts + 1, j.updatedAt = :now " +
           "where j.id = :id and j.status in (com.taskforge.job.JobStatus.PENDING, com.taskforge.job.JobStatus.SCHEDULED) " +
           "and (j.scheduledAt is null or j.scheduledAt <= :now)")
    int claim(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query("update Job j set j.status = com.taskforge.job.JobStatus.FAILED, j.updatedAt = :now " +
           "where j.status = com.taskforge.job.JobStatus.RUNNING and j.updatedAt < :cutoff")
    int recoverStuck(@Param("cutoff") Instant cutoff, @Param("now") Instant now);
}

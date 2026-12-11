package com.taskforge.job;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {
    @Query("select e from OutboxEvent e where e.publishedAt is null and e.availableAt <= :now order by e.createdAt")
    List<OutboxEvent> findPending(@Param("now") Instant now, Pageable pageable);

    @Modifying
    @Transactional
    @Query("update OutboxEvent e set e.publishedAt = :publishedAt where e.id = :id and e.publishedAt is null")
    int markPublished(@Param("id") UUID id, @Param("publishedAt") Instant publishedAt);
}

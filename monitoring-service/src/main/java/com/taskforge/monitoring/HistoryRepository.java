package com.taskforge.monitoring;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface HistoryRepository extends JpaRepository<ExecutionHistory, UUID> {
    List<ExecutionHistory> findByJobIdOrderByOccurredAtDesc(UUID jobId);
    boolean existsByExecutionId(UUID executionId);
}

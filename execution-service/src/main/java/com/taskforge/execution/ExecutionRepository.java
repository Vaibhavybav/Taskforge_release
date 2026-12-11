package com.taskforge.execution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.util.Optional;
public interface ExecutionRepository extends JpaRepository<ExecutionRecord, UUID> { Optional<ExecutionRecord> findByExecutionId(UUID executionId); }

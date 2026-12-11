package com.taskforge.execution;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "execution_records", uniqueConstraints = @UniqueConstraint(name = "uk_execution_id", columnNames = "executionId"))
public class ExecutionRecord {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable = false) private UUID executionId;
    @Column(nullable = false) private UUID jobId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ExecutionState state;
    @Column(length = 2000) private String error;
    private Instant startedAt;
    private Instant finishedAt;
    @Column(nullable = false)
    private boolean monitoringPublished;
    protected ExecutionRecord() {}
    public ExecutionRecord(UUID executionId, UUID jobId) { this.executionId = executionId; this.jobId = jobId; this.state = ExecutionState.RUNNING; this.startedAt = Instant.now(); }
    public UUID getExecutionId() { return executionId; }
    public UUID getJobId() { return jobId; }
    public ExecutionState getState() { return state; }
    public String getError() { return error; }
    public boolean isMonitoringPublished() { return monitoringPublished; }
    public void complete() { state = ExecutionState.COMPLETED; finishedAt = Instant.now(); }
    public void fail(String message) { state = ExecutionState.FAILED; error = message; finishedAt = Instant.now(); }
    public void markMonitoringPublished() { monitoringPublished = true; }
}

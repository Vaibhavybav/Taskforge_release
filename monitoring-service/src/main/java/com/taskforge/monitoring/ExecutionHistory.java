package com.taskforge.monitoring;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "execution_history",
       indexes = @Index(name = "idx_history_job", columnList = "jobId"),
       uniqueConstraints = @UniqueConstraint(name = "uk_history_execution", columnNames = "executionId"))
public class ExecutionHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable = false) private UUID executionId;
    @Column(nullable = false) private UUID jobId;
    @Column(nullable = false, length = 20) private String state;
    @Column(length = 2000) private String error;
    private Instant occurredAt;
    protected ExecutionHistory() {}
    public ExecutionHistory(ExecutionEvent event) { executionId = event.executionId(); jobId = event.jobId(); state = event.state(); error = event.error(); occurredAt = event.occurredAt(); }
    public UUID getId() { return id; }
    public UUID getExecutionId() { return executionId; }
    public UUID getJobId() { return jobId; }
    public String getState() { return state; }
    public String getError() { return error; }
    public Instant getOccurredAt() { return occurredAt; }
}

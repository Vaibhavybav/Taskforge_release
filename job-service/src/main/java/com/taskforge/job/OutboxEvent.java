package com.taskforge.job;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_outbox", indexes = @Index(name = "idx_outbox_pending", columnList = "publishedAt,createdAt"))
public class OutboxEvent {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID jobId;
    @Column(nullable = false)
    private UUID executionId;
    @Column(nullable = false, length = 80)
    private String type;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;
    @Column(nullable = false)
    private int maxRetries;
    @Column(nullable = false)
    private int attempt;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant availableAt;
    private Instant publishedAt;
    @Column(nullable = false)
    private int publishAttempts;

    protected OutboxEvent() {}

    public OutboxEvent(UUID jobId, UUID executionId, String type, String payload, int maxRetries, int attempt) {
        this.id = UUID.randomUUID();
        this.jobId = jobId;
        this.executionId = executionId;
        this.type = type;
        this.payload = payload;
        this.maxRetries = maxRetries;
        this.attempt = attempt;
        this.createdAt = Instant.now();
        this.availableAt = this.createdAt;
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public UUID getExecutionId() { return executionId; }
    public String getType() { return type; }
    public String getPayload() { return payload; }
    public int getMaxRetries() { return maxRetries; }
    public int getAttempt() { return attempt; }
    public Instant getAvailableAt() { return availableAt; }
    public void delayUntil(Instant time) { availableAt = time; }
    public void markPublishAttempt() { publishAttempts++; }
    public void markPublished() { publishedAt = Instant.now(); }
}

package com.taskforge.job;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "jobs", indexes = @Index(name = "idx_jobs_due", columnList = "status,scheduled_at"))
public class Job {
    @Id
    private UUID id;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 80)
    private String type;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobStatus status;
    private Instant scheduledAt;
    @Column(nullable = false)
    private int maxRetries;
    @Column(nullable = false)
    private int attempts;
    private Instant createdAt;
    private Instant updatedAt;

    protected Job() {}

    public Job(String name, String type, String payload, Instant scheduledAt, int maxRetries) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.type = type;
        this.payload = payload;
        this.scheduledAt = scheduledAt;
        this.maxRetries = maxRetries;
        this.status = scheduledAt == null ? JobStatus.PENDING : JobStatus.SCHEDULED;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getPayload() { return payload; }
    public JobStatus getStatus() { return status; }
    public Instant getScheduledAt() { return scheduledAt; }
    public int getMaxRetries() { return maxRetries; }
    public int getAttempts() { return attempts; }
    public void update(String name, String type, String payload, Instant scheduledAt, int maxRetries) {
        this.name = name; this.type = type; this.payload = payload; this.scheduledAt = scheduledAt;
        this.maxRetries = maxRetries;
        if (status != JobStatus.RUNNING) status = scheduledAt == null ? JobStatus.PENDING : JobStatus.SCHEDULED;
    }
    public void markRunning() { status = JobStatus.RUNNING; attempts++; }
    public void markCompleted() { status = JobStatus.COMPLETED; }
    public void markFailed() { status = JobStatus.FAILED; }
    public void recordRetryAttempt() { attempts++; }
}

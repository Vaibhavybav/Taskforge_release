package com.taskforge.monitoring;
import java.time.Instant;
import java.util.UUID;
public record ExecutionEvent(UUID executionId, UUID jobId, String state, String error, Instant occurredAt) {}

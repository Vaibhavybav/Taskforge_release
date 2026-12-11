package com.taskforge.execution;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Component
public class ExecutionListener {
    private final ExecutionRepository records;
    private final RestClient jobs;
    private final RabbitTemplate rabbit;

    public ExecutionListener(ExecutionRepository records, RestClient.Builder builder, RabbitTemplate rabbit,
                             @org.springframework.beans.factory.annotation.Value("${job-service.url:http://job-service:8081}") String url) {
        this.records = records;
        this.jobs = builder.baseUrl(url).build();
        this.rabbit = rabbit;
    }

    @RabbitListener(queues = "taskforge.execution")
    public void execute(DispatchMessage message) {
        ExecutionRecord record = records.findByExecutionId(message.executionId())
                .orElseGet(() -> records.save(new ExecutionRecord(message.executionId(), message.jobId())));
        if (record.isMonitoringPublished()) return;
        if (record.getState() == ExecutionState.COMPLETED || record.getState() == ExecutionState.FAILED) {
            publishAndMark(message, record);
            return;
        }

        try {
            if ("FAIL".equalsIgnoreCase(message.type())) throw new IllegalStateException("Requested job failure");
            jobs.patch().uri("/api/jobs/{id}/status?status=COMPLETED", message.jobId()).retrieve().toBodilessEntity();
            record.complete();
            records.save(record);
        } catch (RuntimeException executionFailure) {
            record.fail(executionFailure.getMessage());
            records.save(record);
            if (message.attempt() < message.maxRetries()) {
                jobs.post().uri("/api/jobs/internal/{id}/retry", message.jobId())
                        .body(new RetryRequest(UUID.randomUUID(), message.attempt() + 1))
                        .retrieve().toBodilessEntity();
            } else {
                jobs.patch().uri("/api/jobs/{id}/status?status=FAILED", message.jobId())
                        .retrieve().toBodilessEntity();
            }
        }
        publishAndMark(message, record);
    }

    private void publishAndMark(DispatchMessage message, ExecutionRecord record) {
        publishEvent(new ExecutionEvent(message.executionId(), message.jobId(), record.getState().name(),
                record.getError(), Instant.now()));
        record.markMonitoringPublished();
        records.save(record);
    }

    private void publishEvent(ExecutionEvent event) {
        CorrelationData correlation = new CorrelationData(event.executionId().toString());
        rabbit.convertAndSend("taskforge.jobs", "execution.event", event, correlation);
        try {
            CorrelationData.Confirm confirm = correlation.getFuture().get(10, TimeUnit.SECONDS);
            if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected monitoring event: " + confirm.getReason());
        } catch (Exception ex) {
            throw new IllegalStateException("Monitoring event was not confirmed by RabbitMQ", ex);
        }
    }

    public record RetryRequest(UUID executionId, int attempt) {}
    public record DispatchMessage(UUID jobId, UUID executionId, String type, String payload, int maxRetries, int attempt, Instant dispatchedAt) {}
    public record ExecutionEvent(UUID executionId, UUID jobId, String state, String error, Instant occurredAt) {}
}

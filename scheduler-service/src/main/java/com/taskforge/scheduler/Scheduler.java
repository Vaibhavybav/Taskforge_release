package com.taskforge.scheduler;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.*;

@Component
public class Scheduler {
    private static final Logger log = LoggerFactory.getLogger(Scheduler.class);
    private final RestClient jobs;
    private final RabbitTemplate rabbit;
    private final String exchange;

    public Scheduler(RestClient.Builder builder, RabbitTemplate rabbit,
                     @Value("${job-service.url:http://job-service:8081}") String jobUrl,
                     @Value("${taskforge.rabbit.exchange:taskforge.jobs}") String exchange) {
        this.jobs = builder.baseUrl(jobUrl).build(); this.rabbit = rabbit; this.exchange = exchange;
    }

    @Scheduled(fixedDelayString = "${scheduler.poll-ms:5000}")
    public void dispatchDueJobs() {
        List<JobView> due = jobs.get().uri("/api/jobs/internal/dispatchable").retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {});
        if (due == null) return;
        for (JobView job : due) {
            try {
                jobs.post().uri("/api/jobs/internal/{id}/claim", job.id()).retrieve().toBodilessEntity();
            } catch (RuntimeException ex) {
                log.error("Failed to create dispatch outbox event for job {}", job.id(), ex);
            }
        }
        publishPendingOutbox();
    }

    private void publishPendingOutbox() {
        List<OutboxView> pending = jobs.get().uri("/api/jobs/internal/outbox?limit=50")
                .retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {});
        if (pending == null) return;
        for (OutboxView event : pending) {
            try {
                CorrelationData correlation = new CorrelationData(event.id().toString());
                rabbit.convertAndSend(exchange, "job.dispatch",
                        new DispatchMessage(event.jobId(), event.executionId(), event.type(), event.payload(),
                                event.maxRetries(), event.attempt(), Instant.now()), correlation);
                CorrelationData.Confirm confirm = correlation.getFuture().get(10, TimeUnit.SECONDS);
                if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected outbox event: " + confirm.getReason());
                jobs.post().uri("/api/jobs/internal/outbox/{id}/published", event.id()).retrieve().toBodilessEntity();
            } catch (Exception ex) {
                log.error("Failed to publish outbox event {}", event.id(), ex);
            }
        }
    }

    public record JobView(UUID id, String type, String payload, int maxRetries) {}
    public record OutboxView(UUID id, UUID jobId, UUID executionId, String type, String payload, int maxRetries, int attempt, Instant availableAt) {}
    public record DispatchMessage(UUID jobId, UUID executionId, String type, String payload, int maxRetries, int attempt, Instant dispatchedAt) {}
}

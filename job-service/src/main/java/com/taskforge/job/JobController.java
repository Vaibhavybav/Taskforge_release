package com.taskforge.job;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final JobRepository repository;
    private final OutboxRepository outbox;
    public JobController(JobRepository repository, OutboxRepository outbox) { this.repository = repository; this.outbox = outbox; }

    @GetMapping
    public List<Job> list() { return repository.findAll(); }
    @GetMapping("/internal/dispatchable")
    public List<Job> dispatchable() {
        return repository.findDispatchable(List.of(JobStatus.PENDING, JobStatus.SCHEDULED), Instant.now());
    }
    @PostMapping("/internal/{id}/claim")
    @Transactional
    public ResponseEntity<Void> claim(@PathVariable UUID id) {
        Job job = repository.findById(id).orElseThrow(() -> new NoSuchElementException("Job not found: " + id));
        if (repository.claim(id, Instant.now()) != 1) return ResponseEntity.status(HttpStatus.CONFLICT).build();
        outbox.save(new OutboxEvent(job.getId(), UUID.randomUUID(), job.getType(), job.getPayload(), job.getMaxRetries(), 0));
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/internal/outbox")
    public List<OutboxEvent> pendingOutbox(@RequestParam(defaultValue = "50") int limit) {
        int boundedLimit = Math.min(Math.max(limit, 1), 100);
        return outbox.findPending(Instant.now(), org.springframework.data.domain.PageRequest.of(0, boundedLimit));
    }
    @PostMapping("/internal/outbox/{id}/published")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markPublished(@PathVariable UUID id) {
        if (outbox.markPublished(id, Instant.now()) != 1) throw new NoSuchElementException("Outbox event not found or already published: " + id);
    }
    @PostMapping("/internal/{id}/retry")
    @Transactional
    public ResponseEntity<Void> retry(@PathVariable UUID id, @Valid @RequestBody RetryRequest request) {
        Job job = get(id);
        if (job.getStatus() != JobStatus.RUNNING) return ResponseEntity.status(HttpStatus.CONFLICT).build();
        job.recordRetryAttempt();
        repository.save(job);
        OutboxEvent event = new OutboxEvent(id, request.executionId(), job.getType(), job.getPayload(), job.getMaxRetries(), request.attempt());
        long delaySeconds = Math.min(300L, 1L << Math.min(request.attempt() - 1, 8));
        event.delayUntil(Instant.now().plusSeconds(delaySeconds));
        outbox.save(event);
        return ResponseEntity.accepted().build();
    }
    @GetMapping("/{id}")
    public Job get(@PathVariable UUID id) { return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Job not found: " + id)); }
    @PostMapping
    public ResponseEntity<Job> create(@Valid @RequestBody JobRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(repository.save(request.toJob()));
    }
    @PutMapping("/{id}")
    public Job update(@PathVariable UUID id, @Valid @RequestBody JobRequest request) {
        Job job = get(id); job.update(request.name(), request.type(), request.payload(), request.scheduledAt(), request.maxRetries());
        return repository.save(job);
    }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { repository.delete(get(id)); }
    @PatchMapping("/{id}/status")
    public Job updateStatus(@PathVariable UUID id, @RequestParam JobStatus status) {
        Job job = get(id);
        switch (status) { case RUNNING -> job.markRunning(); case COMPLETED -> job.markCompleted(); case FAILED -> job.markFailed(); default -> throw new IllegalArgumentException("Unsupported transition"); }
        return repository.save(job);
    }

    public record JobRequest(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 80) String type,
                             @NotBlank String payload, Instant scheduledAt,
                             @Min(0) @Max(20) int maxRetries) {
        Job toJob() { return new Job(name, type, payload, scheduledAt, maxRetries); }
    }
    public record RetryRequest(@NotNull UUID executionId, @Min(1) int attempt) {}
}

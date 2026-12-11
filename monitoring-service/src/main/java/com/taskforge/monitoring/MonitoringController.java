package com.taskforge.monitoring;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {
    private final HistoryRepository repository;
    public MonitoringController(HistoryRepository repository) { this.repository = repository; }
    @GetMapping("/history") public List<ExecutionHistory> history() { return repository.findAll(); }
    @GetMapping("/history/{jobId}") public List<ExecutionHistory> jobHistory(@PathVariable UUID jobId) { return repository.findByJobIdOrderByOccurredAtDesc(jobId); }
    @GetMapping("/statistics") public Map<String, Long> statistics() {
        Map<String, Long> result = new LinkedHashMap<>();
        repository.findAll().forEach(item -> result.merge(item.getState(), 1L, Long::sum));
        return result;
    }
}

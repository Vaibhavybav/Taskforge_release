package com.taskforge.monitoring;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
@Component
public class MonitoringListener {
    private final HistoryRepository repository;
    public MonitoringListener(HistoryRepository repository) { this.repository = repository; }
    @RabbitListener(queues = "taskforge.monitoring")
    public void receive(ExecutionEvent event) {
        if (!repository.existsByExecutionId(event.executionId())) {
            repository.save(new ExecutionHistory(event));
        }
    }
}

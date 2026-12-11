package com.taskforge.monitoring;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.*;
@Configuration
class RabbitConfiguration {
    @Bean DirectExchange jobsExchange(@org.springframework.beans.factory.annotation.Value("${taskforge.rabbit.exchange:taskforge.jobs}") String name) { return new DirectExchange(name, true, false); }
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange("taskforge.dlx", true, false); }
    @Bean Queue monitoringDeadLetterQueue() { return QueueBuilder.durable("taskforge.monitoring.dlq").build(); }
    @Bean Binding monitoringDeadLetterBinding(Queue monitoringDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(monitoringDeadLetterQueue).to(deadLetterExchange).with("taskforge.monitoring.dead");
    }
    @Bean Queue monitoringQueue() {
        return QueueBuilder.durable("taskforge.monitoring")
                .deadLetterExchange("taskforge.dlx")
                .deadLetterRoutingKey("taskforge.monitoring.dead")
                .build();
    }
    @Bean Binding monitoringBinding(Queue monitoringQueue, DirectExchange jobsExchange) { return BindingBuilder.bind(monitoringQueue).to(jobsExchange).with("execution.event"); }
    @Bean Jackson2JsonMessageConverter messageConverter() { return new Jackson2JsonMessageConverter(); }
}

package com.taskforge.execution;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.*;

@Configuration
class RabbitConfiguration {
    @Bean DirectExchange jobsExchange(@org.springframework.beans.factory.annotation.Value("${taskforge.rabbit.exchange:taskforge.jobs}") String name) { return new DirectExchange(name, true, false); }
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange("taskforge.dlx", true, false); }
    @Bean Queue executionDeadLetterQueue() { return QueueBuilder.durable("taskforge.execution.dlq").build(); }
    @Bean Binding executionDeadLetterBinding(Queue executionDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(executionDeadLetterQueue).to(deadLetterExchange).with("taskforge.execution.dead");
    }
    @Bean Queue executionQueue() {
        return QueueBuilder.durable("taskforge.execution")
                .deadLetterExchange("taskforge.dlx")
                .deadLetterRoutingKey("taskforge.execution.dead")
                .build();
    }
    @Bean Binding executionBinding(Queue executionQueue, DirectExchange jobsExchange) { return BindingBuilder.bind(executionQueue).to(jobsExchange).with("job.dispatch"); }
    @Bean Jackson2JsonMessageConverter messageConverter() { return new Jackson2JsonMessageConverter(); }
}

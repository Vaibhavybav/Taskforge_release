package com.taskforge.scheduler;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.*;

@Configuration
class RabbitConfiguration {
    @Bean DirectExchange jobsExchange(@org.springframework.beans.factory.annotation.Value("${taskforge.rabbit.exchange:taskforge.jobs}") String name) { return new DirectExchange(name, true, false); }
    @Bean Jackson2JsonMessageConverter messageConverter() { return new Jackson2JsonMessageConverter(); }
}

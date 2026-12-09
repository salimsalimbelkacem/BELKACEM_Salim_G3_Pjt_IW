package com.revisia.ai.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "revisia.quiz.events";
    public static final String REQUESTED_QUEUE = "quiz.generation.requested";
    public static final String REQUESTED_ROUTING_KEY = "quiz.generation.requested";
    public static final String COMPLETED_ROUTING_KEY = "quiz.generation.completed";
    public static final String FAILED_ROUTING_KEY = "quiz.generation.failed";

    @Bean
    public TopicExchange quizEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue quizGenerationRequestedQueue() {
        return new Queue(REQUESTED_QUEUE, true);
    }

    @Bean
    public Binding quizGenerationRequestedBinding(
            TopicExchange quizEventsExchange,
            Queue quizGenerationRequestedQueue
    ) {
        return BindingBuilder.bind(quizGenerationRequestedQueue)
                .to(quizEventsExchange)
                .with(REQUESTED_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("com.revisia");
        typeMapper.setTypePrecedence(DefaultJackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}

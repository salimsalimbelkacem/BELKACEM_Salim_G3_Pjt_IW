package com.revisia.quiz.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "revisia.quiz.events";
    public static final String REQUESTED_QUEUE = "quiz.generation.requested";
    public static final String COMPLETED_QUEUE = "quiz.generation.completed";
    public static final String FAILED_QUEUE = "quiz.generation.failed";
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
    public Queue quizGenerationCompletedQueue() {
        return new Queue(COMPLETED_QUEUE, true);
    }

    @Bean
    public Queue quizGenerationFailedQueue() {
        return new Queue(FAILED_QUEUE, true);
    }

    @Bean
    public Binding quizGenerationRequestedBinding(
            TopicExchange quizEventsExchange,
            @Qualifier("quizGenerationRequestedQueue") Queue quizGenerationRequestedQueue
    ) {
        return BindingBuilder.bind(quizGenerationRequestedQueue)
                .to(quizEventsExchange)
                .with(REQUESTED_ROUTING_KEY);
    }

    @Bean
    public Binding quizGenerationCompletedBinding(
            TopicExchange quizEventsExchange,
            @Qualifier("quizGenerationCompletedQueue") Queue quizGenerationCompletedQueue
    ) {
        return BindingBuilder.bind(quizGenerationCompletedQueue)
                .to(quizEventsExchange)
                .with(COMPLETED_ROUTING_KEY);
    }

    @Bean
    public Binding quizGenerationFailedBinding(
            TopicExchange quizEventsExchange,
            @Qualifier("quizGenerationFailedQueue") Queue quizGenerationFailedQueue
    ) {
        return BindingBuilder.bind(quizGenerationFailedQueue)
                .to(quizEventsExchange)
                .with(FAILED_ROUTING_KEY);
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

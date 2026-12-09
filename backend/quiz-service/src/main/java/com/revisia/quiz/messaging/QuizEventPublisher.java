package com.revisia.quiz.messaging;

import com.revisia.quiz.exception.GenerationQueueUnavailableException;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class QuizEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public QuizEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishRequested(QuizGenerationRequestedEvent event) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitConfig.EXCHANGE,
                    RabbitConfig.REQUESTED_ROUTING_KEY,
                    event
            );
        } catch (AmqpException ex) {
            throw new GenerationQueueUnavailableException("The quiz generation request could not be queued", ex);
        }
    }
}

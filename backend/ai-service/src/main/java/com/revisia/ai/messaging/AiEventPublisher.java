package com.revisia.ai.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class AiEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public AiEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCompleted(UUID jobId, UUID quizId, List<GeneratedQuestionPayload> questions) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE,
                RabbitConfig.COMPLETED_ROUTING_KEY,
                new QuizGenerationCompletedEvent(jobId, quizId, questions)
        );
    }

    public void publishFailed(UUID jobId, UUID quizId, String reason) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE,
                RabbitConfig.FAILED_ROUTING_KEY,
                new QuizGenerationFailedEvent(jobId, quizId, reason)
        );
    }
}

package com.revisia.quiz.messaging;

import com.revisia.quiz.service.QuizService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class QuizGenerationListener {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationListener.class);

    private final QuizService quizService;

    public QuizGenerationListener(QuizService quizService) {
        this.quizService = quizService;
    }

    @RabbitListener(
            queues = RabbitConfig.COMPLETED_QUEUE,
            autoStartup = "${app.rabbit.listeners-enabled:true}"
    )
    public void onGenerationCompleted(QuizGenerationCompletedEvent event) {
        try {
            quizService.applyGenerationCompleted(event.jobId(), event.quizId(), event.questions());
        } catch (RuntimeException ex) {
            log.warn("Rejecting quiz generation result for job {}", event.jobId(), ex);
            try {
                quizService.failGeneration(event.jobId(), null, ex.getMessage());
            } catch (RuntimeException failureEx) {
                log.error("Could not mark generation job {} as failed", event.jobId(), failureEx);
            }
        }
    }

    @RabbitListener(
            queues = RabbitConfig.FAILED_QUEUE,
            autoStartup = "${app.rabbit.listeners-enabled:true}"
    )
    public void onGenerationFailed(QuizGenerationFailedEvent event) {
        try {
            quizService.failGeneration(event.jobId(), event.quizId(), event.reason());
        } catch (RuntimeException ex) {
            log.error("Could not record generation failure for job {}", event.jobId(), ex);
        }
    }
}

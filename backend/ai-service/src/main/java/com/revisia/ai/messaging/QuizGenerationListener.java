package com.revisia.ai.messaging;

import com.revisia.ai.service.QuizGenerationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class QuizGenerationListener {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationListener.class);

    private final QuizGenerationService generationService;

    public QuizGenerationListener(QuizGenerationService generationService) {
        this.generationService = generationService;
    }

    @RabbitListener(
            queues = RabbitConfig.REQUESTED_QUEUE,
            autoStartup = "${app.rabbit.listeners-enabled:true}"
    )
    public void onGenerationRequested(QuizGenerationRequestedEvent event) {
        try {
            generationService.processRequested(event);
        } catch (RuntimeException ex) {
            log.error("Unexpected error while processing generation job {}", event.jobId(), ex);
        }
    }
}

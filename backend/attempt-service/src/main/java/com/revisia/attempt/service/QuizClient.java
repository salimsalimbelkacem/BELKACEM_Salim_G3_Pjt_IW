package com.revisia.attempt.service;

import com.revisia.attempt.config.CorrelationIdFilter;
import com.revisia.attempt.exception.PublishedQuizNotFoundException;
import com.revisia.attempt.exception.QuizServiceUnavailableException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class QuizClient {

    private final RestClient restClient;

    public QuizClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.internal.secret}") String internalSecret
    ) {
        this.restClient = restClientBuilder
                .defaultHeader("X-Internal-Secret", internalSecret)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
                    if (correlationId != null && !correlationId.isBlank()) {
                        request.getHeaders().set(CorrelationIdFilter.HEADER, correlationId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public QuizAnswerKey fetchAnswerKey(UUID quizId) {
        try {
            QuizAnswerKey answerKey = restClient.get()
                    .uri("http://quiz-service/internal/quizzes/{id}/answer-key", quizId)
                    .retrieve()
                    .body(QuizAnswerKey.class);
            if (answerKey == null) {
                throw new QuizServiceUnavailableException("Quiz service returned an empty response", null);
            }
            return answerKey;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new PublishedQuizNotFoundException(quizId);
            }
            throw new QuizServiceUnavailableException("Quiz service rejected the answer-key request", ex);
        } catch (RestClientException ex) {
            throw new QuizServiceUnavailableException("Quiz service is unavailable", ex);
        } catch (RuntimeException ex) {
            if (ex instanceof PublishedQuizNotFoundException || ex instanceof QuizServiceUnavailableException) {
                throw ex;
            }
            throw new QuizServiceUnavailableException("Quiz service is unavailable", ex);
        }
    }
}

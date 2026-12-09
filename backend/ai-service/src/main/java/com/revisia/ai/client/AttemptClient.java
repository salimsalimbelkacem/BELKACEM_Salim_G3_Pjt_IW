package com.revisia.ai.client;

import com.revisia.ai.config.CorrelationIdFilter;
import com.revisia.ai.exception.AttemptContextNotFoundException;
import com.revisia.ai.exception.AttemptServiceUnavailableException;
import com.revisia.ai.exception.ExplanationUnavailableException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class AttemptClient {

    private final RestClient restClient;

    public AttemptClient(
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

    public ExplanationContext fetchContext(UUID attemptId, UUID questionId, UUID studentId) {
        try {
            ExplanationContext context = restClient.get()
                    .uri("http://attempt-service/internal/attempts/{attemptId}/questions/{questionId}/context?studentId={studentId}",
                            attemptId, questionId, studentId)
                    .retrieve()
                    .body(ExplanationContext.class);
            if (context == null) {
                throw new AttemptServiceUnavailableException("Attempt service returned an empty response", null);
            }
            return context;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new AttemptContextNotFoundException("Attempt or question context was not found");
            }
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                throw new ExplanationUnavailableException("Only failed questions can be explained");
            }
            throw new AttemptServiceUnavailableException("Attempt service rejected the context request", ex);
        } catch (RestClientException ex) {
            throw new AttemptServiceUnavailableException("Attempt service is unavailable", ex);
        } catch (RuntimeException ex) {
            if (ex instanceof AttemptContextNotFoundException
                    || ex instanceof ExplanationUnavailableException
                    || ex instanceof AttemptServiceUnavailableException) {
                throw ex;
            }
            throw new AttemptServiceUnavailableException("Attempt service is unavailable", ex);
        }
    }
}

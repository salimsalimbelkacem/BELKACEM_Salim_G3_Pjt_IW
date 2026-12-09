package com.revisia.ai.client;

import com.revisia.ai.config.CorrelationIdFilter;
import com.revisia.ai.exception.CourseNotFoundException;
import com.revisia.ai.exception.CourseServiceUnavailableException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class CourseClient {

    private final RestClient restClient;

    public CourseClient(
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

    public CourseText fetchText(UUID courseId) {
        try {
            CourseText courseText = restClient.get()
                    .uri("http://course-service/internal/courses/{id}/text", courseId)
                    .retrieve()
                    .body(CourseText.class);
            if (courseText == null || courseText.text() == null || courseText.text().isBlank()) {
                throw new CourseServiceUnavailableException("Course service returned empty text", null);
            }
            return courseText;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new CourseNotFoundException("Course " + courseId + " was not found");
            }
            throw new CourseServiceUnavailableException("Course service rejected the text request", ex);
        } catch (RestClientException ex) {
            throw new CourseServiceUnavailableException("Course service is unavailable", ex);
        } catch (RuntimeException ex) {
            if (ex instanceof CourseNotFoundException || ex instanceof CourseServiceUnavailableException) {
                throw ex;
            }
            throw new CourseServiceUnavailableException("Course service is unavailable", ex);
        }
    }
}

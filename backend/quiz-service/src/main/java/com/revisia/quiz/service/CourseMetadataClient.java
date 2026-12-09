package com.revisia.quiz.service;

import com.revisia.quiz.config.CorrelationIdFilter;
import com.revisia.quiz.exception.CourseNotFoundException;
import com.revisia.quiz.exception.CourseServiceUnavailableException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class CourseMetadataClient {

    private final RestClient restClient;

    public CourseMetadataClient(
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

    public CourseMetadata fetch(UUID courseId) {
        try {
            CourseMetadata metadata = restClient.get()
                    .uri("http://course-service/internal/courses/{id}/metadata", courseId)
                    .retrieve()
                    .body(CourseMetadata.class);
            if (metadata == null) {
                throw new CourseServiceUnavailableException("Course service returned an empty response", null);
            }
            return metadata;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new CourseNotFoundException(courseId);
            }
            throw new CourseServiceUnavailableException("Course service rejected the metadata request", ex);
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

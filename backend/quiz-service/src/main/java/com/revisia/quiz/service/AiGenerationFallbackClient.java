package com.revisia.quiz.service;

import com.revisia.ai.grpc.AiServiceGrpc;
import com.revisia.ai.grpc.GenerateQuizRequest;
import com.revisia.ai.grpc.GenerateQuizResponse;
import com.revisia.quiz.config.AiGrpcProperties;
import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.exception.GenerationQueueUnavailableException;
import com.revisia.quiz.messaging.GeneratedAnswerPayload;
import com.revisia.quiz.messaging.GeneratedQuestionPayload;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class AiGenerationFallbackClient {

    private final AiGrpcProperties properties;
    private volatile ManagedChannel channel;
    private volatile AiServiceGrpc.AiServiceBlockingStub stub;

    public AiGenerationFallbackClient(AiGrpcProperties properties) {
        this.properties = properties;
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public List<GeneratedQuestionPayload> generate(
            UUID jobId,
            UUID quizId,
            UUID courseId,
            UUID ownerId,
            Difficulty difficulty,
            int questionCount
    ) {
        GenerateQuizRequest request = GenerateQuizRequest.newBuilder()
                .setJobId(jobId.toString())
                .setQuizId(quizId.toString())
                .setCourseId(courseId.toString())
                .setOwnerId(ownerId.toString())
                .setDifficulty(difficulty.name())
                .setQuestionCount(questionCount)
                .build();
        try {
            GenerateQuizResponse response = stub()
                    .withDeadlineAfter(properties.getDeadlineSeconds(), TimeUnit.SECONDS)
                    .generateQuiz(request);
            return response.getQuestionsList().stream()
                    .map(question -> new GeneratedQuestionPayload(
                            question.getPrompt(),
                            question.getExplanation().isBlank() ? null : question.getExplanation(),
                            question.getAnswersList().stream()
                                    .map(answer -> new GeneratedAnswerPayload(
                                            answer.getText(),
                                            answer.getCorrect(),
                                            answer.getPosition()
                                    ))
                                    .toList()
                    ))
                    .toList();
        } catch (StatusRuntimeException ex) {
            throw new GenerationQueueUnavailableException(
                    "AI gRPC fallback failed: " + ex.getStatus().getCode(),
                    ex
            );
        }
    }

    private AiServiceGrpc.AiServiceBlockingStub stub() {
        AiServiceGrpc.AiServiceBlockingStub current = stub;
        if (current == null) {
            synchronized (this) {
                current = stub;
                if (current == null) {
                    channel = ManagedChannelBuilder
                            .forAddress(properties.getHost(), properties.getPort())
                            .usePlaintext()
                            .build();
                    current = AiServiceGrpc.newBlockingStub(channel);
                    stub = current;
                }
            }
        }
        return current;
    }

    @PreDestroy
    public void shutdown() {
        ManagedChannel current = channel;
        if (current != null) {
            current.shutdownNow();
        }
    }
}

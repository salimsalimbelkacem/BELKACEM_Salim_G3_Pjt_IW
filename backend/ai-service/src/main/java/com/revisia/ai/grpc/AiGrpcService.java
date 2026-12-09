package com.revisia.ai.grpc;

import com.revisia.ai.client.ExplanationContext;
import com.revisia.ai.exception.AiOutputException;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.exception.AttemptContextNotFoundException;
import com.revisia.ai.exception.AttemptServiceUnavailableException;
import com.revisia.ai.exception.CourseNotFoundException;
import com.revisia.ai.exception.CourseServiceUnavailableException;
import com.revisia.ai.exception.ExplanationUnavailableException;
import com.revisia.ai.exception.InvalidAiRequestException;
import com.revisia.ai.service.AiGenerationResult;
import com.revisia.ai.service.AiQuestion;
import com.revisia.ai.service.ExplanationService;
import com.revisia.ai.service.QuizGenerationService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public class AiGrpcService extends AiServiceGrpc.AiServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(AiGrpcService.class);

    private final QuizGenerationService generationService;
    private final ExplanationService explanationService;

    public AiGrpcService(QuizGenerationService generationService, ExplanationService explanationService) {
        this.generationService = generationService;
        this.explanationService = explanationService;
    }

    @Override
    public void generateQuiz(GenerateQuizRequest request, StreamObserver<GenerateQuizResponse> responseObserver) {
        try {
            AiGenerationResult result = generationService.generate(
                    uuid(request.getJobId(), "job_id"),
                    uuid(request.getQuizId(), "quiz_id"),
                    uuid(request.getCourseId(), "course_id"),
                    request.getDifficulty(),
                    request.getQuestionCount()
            );
            GenerateQuizResponse.Builder response = GenerateQuizResponse.newBuilder()
                    .setProvider(result.provider())
                    .setModel(result.model());
            for (AiQuestion question : result.questions()) {
                GeneratedQuestion.Builder generatedQuestion = GeneratedQuestion.newBuilder()
                        .setPrompt(question.prompt());
                if (question.explanation() != null) {
                    generatedQuestion.setExplanation(question.explanation());
                }
                for (var answer : question.answers()) {
                    generatedQuestion.addAnswers(GeneratedAnswer.newBuilder()
                            .setText(answer.text())
                            .setCorrect(answer.correct())
                            .setPosition(answer.position())
                            .build());
                }
                response.addQuestions(generatedQuestion.build());
            }
            responseObserver.onNext(response.build());
            responseObserver.onCompleted();
        } catch (RuntimeException ex) {
            handleError("generateQuiz", ex, responseObserver);
        }
    }

    @Override
    public void explainQuestion(
            ExplainQuestionRequest request,
            StreamObserver<ExplainQuestionResponse> responseObserver
    ) {
        try {
            UUID attemptId = uuid(request.getAttemptId(), "attempt_id");
            UUID studentId = uuid(request.getStudentId(), "student_id");
            UUID questionId = uuid(request.getQuestionId(), "question_id");
            ExplanationContext context = explanationService.loadContext(attemptId, questionId, studentId);
            StringBuilder text = new StringBuilder();
            var result = explanationService.explain(context, text::append);
            responseObserver.onNext(ExplainQuestionResponse.newBuilder()
                    .setExplanation(text.toString())
                    .setProvider(result.provider())
                    .setModel(result.model())
                    .build());
            responseObserver.onCompleted();
        } catch (RuntimeException ex) {
            handleError("explainQuestion", ex, responseObserver);
        }
    }

    private UUID uuid(String value, String field) {
        try {
            return UUID.fromString(value);
        } catch (RuntimeException ex) {
            throw new InvalidAiRequestException("Invalid " + field + ": " + value);
        }
    }

    private void handleError(String operation, RuntimeException ex, StreamObserver<?> responseObserver) {
        log.warn("gRPC {} failed: {}", operation, ex.getMessage());
        Status status;
        String description;
        if (ex instanceof InvalidAiRequestException || ex instanceof IllegalArgumentException) {
            status = Status.INVALID_ARGUMENT;
            description = ex.getMessage();
        } else if (ex instanceof CourseNotFoundException || ex instanceof AttemptContextNotFoundException) {
            status = Status.NOT_FOUND;
            description = ex.getMessage();
        } else if (ex instanceof ExplanationUnavailableException) {
            status = Status.FAILED_PRECONDITION;
            description = ex.getMessage();
        } else if (ex instanceof CourseServiceUnavailableException
                || ex instanceof AttemptServiceUnavailableException
                || ex instanceof AiProviderException) {
            status = Status.UNAVAILABLE;
            description = "An AI dependency is unavailable";
        } else if (ex instanceof AiOutputException) {
            status = Status.INTERNAL;
            description = "The AI provider returned an invalid response";
        } else {
            status = Status.INTERNAL;
            description = "AI operation failed";
        }
        responseObserver.onError(status.withDescription(description).asRuntimeException());
    }
}

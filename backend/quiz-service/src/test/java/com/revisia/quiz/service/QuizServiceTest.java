package com.revisia.quiz.service;

import com.revisia.quiz.dto.GenerateQuizResponse;
import com.revisia.quiz.dto.PublicationResponse;
import com.revisia.quiz.dto.QuizGenerationRequest;
import com.revisia.quiz.dto.UpdateQuizRequest;
import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.GenerationStatus;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizGenerationJob;
import com.revisia.quiz.entity.QuizStatus;
import com.revisia.quiz.exception.GenerationQueueUnavailableException;
import com.revisia.quiz.exception.QuizConflictException;
import com.revisia.quiz.messaging.GeneratedAnswerPayload;
import com.revisia.quiz.messaging.GeneratedQuestionPayload;
import com.revisia.quiz.messaging.QuizEventPublisher;
import com.revisia.quiz.messaging.QuizGenerationRequestedEvent;
import com.revisia.quiz.repository.AnswerRepository;
import com.revisia.quiz.repository.QuestionRepository;
import com.revisia.quiz.repository.QuizGenerationJobRepository;
import com.revisia.quiz.repository.QuizRepository;
import com.revisia.quiz.security.AuthenticatedUser;
import com.revisia.quiz.security.UserRole;
import com.revisia.quiz.ws.QuizNotificationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

    @Mock
    private QuizRepository quizRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private AnswerRepository answerRepository;

    @Mock
    private QuizGenerationJobRepository jobRepository;

    @Mock
    private CourseMetadataClient courseMetadataClient;

    @Mock
    private QuizEventPublisher eventPublisher;

    @Mock
    private AiGenerationFallbackClient generationFallbackClient;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private QuizService service;

    private final UUID ownerId = UUID.randomUUID();
    private final AuthenticatedUser teacher = new AuthenticatedUser(
            ownerId,
            "teacher@revisia.local",
            "Teacher",
            UserRole.TEACHER
    );

    @BeforeEach
    void setUp() {
        service = new QuizService(
                quizRepository,
                questionRepository,
                answerRepository,
                jobRepository,
                new QuizQuestionValidator(),
                courseMetadataClient,
                eventPublisher,
                generationFallbackClient,
                applicationEventPublisher
        );
    }

    @Test
    void queuesGenerationForCourseOwner() {
        UUID courseId = UUID.randomUUID();
        when(courseMetadataClient.fetch(courseId)).thenReturn(new CourseMetadata(courseId, ownerId, "Réseaux"));
        when(quizRepository.save(any(Quiz.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jobRepository.save(any(QuizGenerationJob.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GenerateQuizResponse response = service.requestGeneration(
                courseId,
                new QuizGenerationRequest(Difficulty.EASY, 5),
                teacher
        );

        assertThat(response.status()).isEqualTo(GenerationStatus.PENDING);
        assertThat(response.jobId()).isNotNull();
        assertThat(response.quizId()).isNotNull();

        ArgumentCaptor<QuizGenerationRequestedEvent> eventCaptor =
                ArgumentCaptor.forClass(QuizGenerationRequestedEvent.class);
        verify(eventPublisher).publishRequested(eventCaptor.capture());
        assertThat(eventCaptor.getValue().jobId()).isEqualTo(response.jobId());
        assertThat(eventCaptor.getValue().questionCount()).isEqualTo(5);
        verify(quizRepository).save(any(Quiz.class));
        verify(jobRepository).save(any(QuizGenerationJob.class));
    }

    @Test
    void rejectsGenerationWhenTeacherDoesNotOwnCourse() {
        UUID courseId = UUID.randomUUID();
        when(courseMetadataClient.fetch(courseId)).thenReturn(new CourseMetadata(courseId, UUID.randomUUID(), "Réseaux"));

        assertThatThrownBy(() -> service.requestGeneration(
                courseId,
                new QuizGenerationRequest(Difficulty.EASY, 5),
                teacher
        )).isInstanceOf(AccessDeniedException.class);

        verify(eventPublisher, never()).publishRequested(any());
        verify(quizRepository, never()).save(any());
    }

    @Test
    void fallsBackToSynchronousAiWhenQueueUnavailable() {
        UUID courseId = UUID.randomUUID();
        when(courseMetadataClient.fetch(courseId)).thenReturn(new CourseMetadata(courseId, ownerId, "Réseaux"));
        doThrow(new GenerationQueueUnavailableException("Rabbit unavailable", null))
                .when(eventPublisher).publishRequested(any());
        when(generationFallbackClient.isEnabled()).thenReturn(true);
        when(generationFallbackClient.generate(any(), any(), any(), any(), any(), anyInt()))
                .thenReturn(generatedQuestions(5));

        java.util.concurrent.atomic.AtomicReference<Quiz> savedQuiz = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<QuizGenerationJob> savedJob =
                new java.util.concurrent.atomic.AtomicReference<>();
        when(quizRepository.save(any(Quiz.class))).thenAnswer(invocation -> {
            savedQuiz.set(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        when(jobRepository.save(any(QuizGenerationJob.class))).thenAnswer(invocation -> {
            savedJob.set(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        when(quizRepository.findById(any())).thenAnswer(invocation -> Optional.ofNullable(savedQuiz.get()));
        when(jobRepository.findById(any())).thenAnswer(invocation -> Optional.ofNullable(savedJob.get()));
        when(questionRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        GenerateQuizResponse response = service.requestGeneration(
                courseId,
                new QuizGenerationRequest(Difficulty.EASY, 5),
                teacher
        );

        assertThat(response.status()).isEqualTo(GenerationStatus.COMPLETED);
        assertThat(savedJob.get().getStatus()).isEqualTo(GenerationStatus.COMPLETED);
        assertThat(savedQuiz.get().getQuestionCount()).isEqualTo(5);
        verify(questionRepository).saveAll(anyList());
    }

    @Test
    void rethrowsQueueFailureWhenFallbackIsUnavailable() {
        UUID courseId = UUID.randomUUID();
        when(courseMetadataClient.fetch(courseId)).thenReturn(new CourseMetadata(courseId, ownerId, "Réseaux"));
        when(quizRepository.save(any(Quiz.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jobRepository.save(any(QuizGenerationJob.class))).thenAnswer(invocation -> invocation.getArgument(0));
        GenerationQueueUnavailableException failure =
                new GenerationQueueUnavailableException("Rabbit unavailable", null);
        doThrow(failure).when(eventPublisher).publishRequested(any());
        when(generationFallbackClient.isEnabled()).thenReturn(true);
        when(generationFallbackClient.generate(any(), any(), any(), any(), any(), anyInt()))
                .thenThrow(new GenerationQueueUnavailableException("gRPC unavailable", null));

        assertThatThrownBy(() -> service.requestGeneration(
                courseId,
                new QuizGenerationRequest(Difficulty.EASY, 5),
                teacher
        )).isSameAs(failure);

        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rejectsUpdateOfPublishedQuiz() {
        UUID quizId = UUID.randomUUID();
        Quiz quiz = quiz(quizId, QuizStatus.PUBLISHED, 5);
        when(quizRepository.findByIdAndOwnerId(quizId, ownerId)).thenReturn(Optional.of(quiz));

        assertThatThrownBy(() -> service.updateQuiz(
                quizId,
                new UpdateQuizRequest("Nouveau titre", null),
                teacher
        )).isInstanceOf(QuizConflictException.class);

        verify(quizRepository, never()).save(quiz);
    }

    @Test
    void appliesGeneratedQuestionsAndCompletesJob() {
        UUID jobId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Quiz quiz = quiz(quizId, QuizStatus.DRAFT, 0);
        QuizGenerationJob job = new QuizGenerationJob(
                jobId,
                quizId,
                courseId,
                ownerId,
                Difficulty.MEDIUM,
                5,
                GenerationStatus.PENDING,
                null,
                Instant.now(),
                Instant.now()
        );
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(quizRepository.findById(quizId)).thenReturn(Optional.of(quiz));
        when(questionRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.applyGenerationCompleted(jobId, quizId, generatedQuestions(5));

        assertThat(job.getStatus()).isEqualTo(GenerationStatus.COMPLETED);
        assertThat(quiz.getQuestionCount()).isEqualTo(5);
        verify(questionRepository).saveAll(anyList());
        verify(jobRepository).save(job);
        ArgumentCaptor<Object> notificationCaptor = ArgumentCaptor.forClass(Object.class);
        verify(applicationEventPublisher).publishEvent(notificationCaptor.capture());
        assertThat(notificationCaptor.getValue()).isInstanceOf(QuizNotificationEvent.class);
    }

    @Test
    void publishIsIdempotentForPublishedQuiz() {
        UUID quizId = UUID.randomUUID();
        Quiz quiz = quiz(quizId, QuizStatus.PUBLISHED, 5);
        when(quizRepository.findByIdAndOwnerId(quizId, ownerId)).thenReturn(Optional.of(quiz));

        PublicationResponse response = service.publishQuiz(quizId, teacher);

        assertThat(response.status()).isEqualTo("PUBLISHED");
        assertThat(response.quizId()).isEqualTo(quizId);
        verify(questionRepository, never()).findByQuizIdOrderByPositionAsc(any());
        verify(quizRepository, never()).save(any());
    }

    @Test
    void rejectsDeletionOfPublishedQuiz() {
        UUID quizId = UUID.randomUUID();
        Quiz quiz = quiz(quizId, QuizStatus.PUBLISHED, 5);
        when(quizRepository.findByIdAndOwnerId(quizId, ownerId)).thenReturn(Optional.of(quiz));

        assertThatThrownBy(() -> service.deleteQuiz(quizId, teacher))
                .isInstanceOf(QuizConflictException.class);

        verify(quizRepository, never()).delete(any());
    }

    @Test
    void ignoresGenerationResultForCompletedJob() {
        UUID jobId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        QuizGenerationJob job = new QuizGenerationJob(
                jobId,
                quizId,
                UUID.randomUUID(),
                ownerId,
                Difficulty.EASY,
                5,
                GenerationStatus.COMPLETED,
                null,
                Instant.now(),
                Instant.now()
        );
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));

        service.applyGenerationCompleted(jobId, quizId, generatedQuestions(5));

        verify(quizRepository, never()).findById(any());
        verify(questionRepository, never()).saveAll(anyList());
        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    private Quiz quiz(UUID id, QuizStatus status, int questionCount) {
        Instant now = Instant.now();
        return new Quiz(
                id,
                UUID.randomUUID(),
                ownerId,
                "Quiz",
                "Description",
                Difficulty.EASY,
                status,
                questionCount,
                now,
                now,
                status == QuizStatus.PUBLISHED ? now : null
        );
    }

    private List<GeneratedQuestionPayload> generatedQuestions(int count) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(index -> new GeneratedQuestionPayload(
                        "Question " + index,
                        "Explanation " + index,
                        List.of(
                                new GeneratedAnswerPayload("Correct " + index, true, 0),
                                new GeneratedAnswerPayload("Wrong " + index, false, 1)
                        )
                ))
                .toList();
    }
}

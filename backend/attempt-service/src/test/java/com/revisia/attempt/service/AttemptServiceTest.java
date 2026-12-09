package com.revisia.attempt.service;

import com.revisia.attempt.dto.AttemptAnswerRequest;
import com.revisia.attempt.dto.AttemptDetailResponse;
import com.revisia.attempt.dto.AttemptSubmissionRequest;
import com.revisia.attempt.dto.ExplanationContextResponse;
import com.revisia.attempt.dto.QuizStatisticsResponse;
import com.revisia.attempt.entity.Attempt;
import com.revisia.attempt.entity.AttemptAnswer;
import com.revisia.attempt.exception.AttemptNotFoundException;
import com.revisia.attempt.exception.ExplanationNotAvailableException;
import com.revisia.attempt.exception.InvalidAttemptRequestException;
import com.revisia.attempt.repository.AttemptAnswerRepository;
import com.revisia.attempt.repository.AttemptRepository;
import com.revisia.attempt.repository.FailedQuestionProjection;
import com.revisia.attempt.security.AuthenticatedUser;
import com.revisia.attempt.security.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttemptServiceTest {

    @Mock
    private AttemptRepository attemptRepository;

    @Mock
    private AttemptAnswerRepository answerRepository;

    @Mock
    private QuizClient quizClient;

    private AttemptService service;

    private final UUID quizId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID teacherId = UUID.randomUUID();
    private final UUID studentId = UUID.randomUUID();

    private final AuthenticatedUser student = new AuthenticatedUser(
            studentId,
            "student@revisia.local",
            "Student",
            UserRole.STUDENT
    );

    private final AuthenticatedUser teacher = new AuthenticatedUser(
            teacherId,
            "teacher@revisia.local",
            "Teacher",
            UserRole.TEACHER
    );

    @BeforeEach
    void setUp() {
        service = new AttemptService(attemptRepository, answerRepository, quizClient);
    }

    @Test
    void submitsAttemptAndSnapshotsScoredAnswers() {
        QuizAnswerKey key = answerKey(5);
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(key);
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(invocation -> invocation.getArgument(0));
        List<AttemptAnswerRequest> answers = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            QuizAnswerKeyQuestion question = key.questions().get(index);
            QuizAnswerKeyAnswer choice = index < 3
                    ? question.answers().get(0)
                    : question.answers().get(1);
            answers.add(new AttemptAnswerRequest(question.questionId(), choice.answerId()));
        }

        AttemptDetailResponse response = service.submit(new AttemptSubmissionRequest(quizId, answers), student);

        assertThat(response.quizId()).isEqualTo(quizId);
        assertThat(response.courseId()).isEqualTo(courseId);
        assertThat(response.quizOwnerId()).isEqualTo(teacherId);
        assertThat(response.studentId()).isEqualTo(studentId);
        assertThat(response.totalQuestions()).isEqualTo(5);
        assertThat(response.correctAnswers()).isEqualTo(3);
        assertThat(response.score()).isEqualByComparingTo(new BigDecimal("60.00"));
        assertThat(response.answers()).hasSize(5);
        assertThat(response.answers().get(0).selectedAnswerText()).isEqualTo("Correct 0");
        assertThat(response.answers().get(4).correct()).isFalse();
        assertThat(response.answers().get(4).correctAnswerText()).isEqualTo("Correct 4");

        ArgumentCaptor<Attempt> captor = ArgumentCaptor.forClass(Attempt.class);
        verify(attemptRepository).save(captor.capture());
        assertThat(captor.getValue().getAnswers()).hasSize(5);
        assertThat(captor.getValue().getAnswers().get(0).getAttempt()).isSameAs(captor.getValue());
    }

    @Test
    void rejectsSubmissionWithMissingAnswer() {
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(answerKey(5));
        List<AttemptAnswerRequest> answers = List.of(new AttemptAnswerRequest(UUID.randomUUID(), UUID.randomUUID()));

        assertThatThrownBy(() -> service.submit(new AttemptSubmissionRequest(quizId, answers), student))
                .isInstanceOf(InvalidAttemptRequestException.class)
                .hasMessageContaining("All questions");

        verify(attemptRepository, never()).save(any());
    }

    @Test
    void rejectsSubmissionWithDuplicateQuestion() {
        QuizAnswerKey key = answerKey(5);
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(key);
        QuizAnswerKeyQuestion first = key.questions().get(0);
        List<AttemptAnswerRequest> answers = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            answers.add(new AttemptAnswerRequest(first.questionId(), first.answers().get(0).answerId()));
        }

        assertThatThrownBy(() -> service.submit(new AttemptSubmissionRequest(quizId, answers), student))
                .isInstanceOf(InvalidAttemptRequestException.class)
                .hasMessageContaining("exactly once");
    }

    @Test
    void rejectsAnswerThatBelongsToAnotherQuestion() {
        QuizAnswerKey key = answerKey(5);
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(key);
        List<AttemptAnswerRequest> answers = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            QuizAnswerKeyQuestion question = key.questions().get(index);
            UUID answerId = index == 0
                    ? key.questions().get(1).answers().get(0).answerId()
                    : question.answers().get(0).answerId();
            answers.add(new AttemptAnswerRequest(question.questionId(), answerId));
        }

        assertThatThrownBy(() -> service.submit(new AttemptSubmissionRequest(quizId, answers), student))
                .isInstanceOf(InvalidAttemptRequestException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void rejectsTeacherSubmission() {
        assertThatThrownBy(() -> service.submit(
                new AttemptSubmissionRequest(quizId, List.of()),
                teacher
        )).isInstanceOf(AccessDeniedException.class);

        verify(quizClient, never()).fetchAnswerKey(any());
    }

    @Test
    void studentCanOnlyReadOwnAttempt() {
        UUID attemptId = UUID.randomUUID();
        Attempt attempt = attempt(attemptId, studentId);
        when(attemptRepository.findByIdAndStudentId(attemptId, studentId)).thenReturn(Optional.of(attempt));

        AttemptDetailResponse response = service.findAttempt(attemptId, student);

        assertThat(response.id()).isEqualTo(attemptId);
    }

    @Test
    void teacherCanOnlyReadAttemptForOwnedQuiz() {
        UUID attemptId = UUID.randomUUID();
        when(attemptRepository.findByIdAndQuizOwnerId(attemptId, teacherId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findAttempt(attemptId, teacher))
                .isInstanceOf(AttemptNotFoundException.class);
    }

    @Test
    void rejectsInvalidPageSize() {
        assertThatThrownBy(() -> service.findMyAttempts(student, 0, 101, null))
                .isInstanceOf(InvalidAttemptRequestException.class);
    }

    @Test
    void statisticsComputesAverageAndFailureRates() {
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(answerKey(5));
        when(attemptRepository.countByQuizId(quizId)).thenReturn(4L);
        when(attemptRepository.countDistinctStudentsByQuizId(quizId)).thenReturn(3L);
        when(attemptRepository.averageScoreByQuizId(quizId)).thenReturn(new BigDecimal("62.5"));
        UUID failedQuestionId = UUID.randomUUID();
        when(answerRepository.findMostFailedQuestions(eq(quizId), any()))
                .thenReturn(List.of(failure(failedQuestionId, "Question", 3)));

        QuizStatisticsResponse response = service.statistics(teacher, quizId);

        assertThat(response.quizTitle()).isEqualTo("Quiz title");
        assertThat(response.attemptCount()).isEqualTo(4);
        assertThat(response.studentCount()).isEqualTo(3);
        assertThat(response.averageScore()).isEqualByComparingTo(new BigDecimal("62.50"));
        assertThat(response.mostFailedQuestions()).hasSize(1);
        assertThat(response.mostFailedQuestions().get(0).failureRate())
                .isEqualByComparingTo(new BigDecimal("75.00"));
    }

    @Test
    void nonOwnerTeacherCannotReadStatistics() {
        UUID otherTeacher = UUID.randomUUID();
        AuthenticatedUser intruder = new AuthenticatedUser(otherTeacher, "other@revisia.local", "Other", UserRole.TEACHER);
        when(quizClient.fetchAnswerKey(quizId)).thenReturn(answerKey(5));

        assertThatThrownBy(() -> service.statistics(intruder, quizId))
                .isInstanceOf(AccessDeniedException.class);

        verify(attemptRepository, never()).countByQuizId(any());
    }

    @Test
    void returnsExplanationContextForFailedQuestion() {
        UUID attemptId = UUID.randomUUID();
        UUID questionId = UUID.randomUUID();
        Attempt attempt = attempt(attemptId, studentId);
        AttemptAnswer answer = new AttemptAnswer(
                UUID.randomUUID(),
                attempt,
                questionId,
                0,
                "Prompt",
                UUID.randomUUID(),
                "Selected",
                UUID.randomUUID(),
                "Correct",
                "Explanation",
                false
        );
        when(answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)).thenReturn(Optional.of(answer));

        ExplanationContextResponse response = service.explanationContext(attemptId, questionId, studentId);

        assertThat(response.prompt()).isEqualTo("Prompt");
        assertThat(response.correctAnswerText()).isEqualTo("Correct");
        assertThat(response.correct()).isFalse();
    }

    @Test
    void rejectsExplanationForCorrectQuestion() {
        UUID attemptId = UUID.randomUUID();
        UUID questionId = UUID.randomUUID();
        Attempt attempt = attempt(attemptId, studentId);
        AttemptAnswer answer = new AttemptAnswer(
                UUID.randomUUID(),
                attempt,
                questionId,
                0,
                "Prompt",
                UUID.randomUUID(),
                "Correct",
                UUID.randomUUID(),
                "Correct",
                "Explanation",
                true
        );
        when(answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)).thenReturn(Optional.of(answer));

        assertThatThrownBy(() -> service.explanationContext(attemptId, questionId, studentId))
                .isInstanceOf(ExplanationNotAvailableException.class);
    }

    @Test
    void rejectsExplanationForAnotherStudent() {
        UUID attemptId = UUID.randomUUID();
        UUID questionId = UUID.randomUUID();
        Attempt attempt = attempt(attemptId, UUID.randomUUID());
        AttemptAnswer answer = new AttemptAnswer(
                UUID.randomUUID(),
                attempt,
                questionId,
                0,
                "Prompt",
                UUID.randomUUID(),
                "Selected",
                UUID.randomUUID(),
                "Correct",
                "Explanation",
                false
        );
        when(answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)).thenReturn(Optional.of(answer));

        assertThatThrownBy(() -> service.explanationContext(attemptId, questionId, studentId))
                .isInstanceOf(AttemptNotFoundException.class);
    }

    private Attempt attempt(UUID attemptId, UUID ownerStudentId) {
        return new Attempt(
                attemptId,
                quizId,
                courseId,
                teacherId,
                ownerStudentId,
                "Quiz title",
                5,
                3,
                new BigDecimal("60.00"),
                Instant.now()
        );
    }

    private QuizAnswerKey answerKey(int questionCount) {
        List<QuizAnswerKeyQuestion> questions = new ArrayList<>();
        for (int index = 0; index < questionCount; index++) {
            UUID questionId = UUID.randomUUID();
            List<QuizAnswerKeyAnswer> answers = List.of(
                    new QuizAnswerKeyAnswer(UUID.randomUUID(), "Correct " + index, true, 0),
                    new QuizAnswerKeyAnswer(UUID.randomUUID(), "Wrong one " + index, false, 1),
                    new QuizAnswerKeyAnswer(UUID.randomUUID(), "Wrong two " + index, false, 2),
                    new QuizAnswerKeyAnswer(UUID.randomUUID(), "Wrong three " + index, false, 3)
            );
            questions.add(new QuizAnswerKeyQuestion(questionId, "Question " + index, "Explanation " + index, answers));
        }
        return new QuizAnswerKey(quizId, courseId, teacherId, "Quiz title", questionCount, questions);
    }

    private FailedQuestionProjection failure(UUID questionId, String prompt, long count) {
        return new FailedQuestionProjection() {
            @Override
            public UUID getQuestionId() {
                return questionId;
            }

            @Override
            public String getPrompt() {
                return prompt;
            }

            @Override
            public long getFailureCount() {
                return count;
            }
        };
    }
}

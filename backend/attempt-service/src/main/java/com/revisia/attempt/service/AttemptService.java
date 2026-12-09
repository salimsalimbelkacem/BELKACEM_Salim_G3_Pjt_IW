package com.revisia.attempt.service;

import com.revisia.attempt.dto.AttemptAnswerRequest;
import com.revisia.attempt.dto.AttemptDetailResponse;
import com.revisia.attempt.dto.AttemptPageResponse;
import com.revisia.attempt.dto.AttemptSubmissionRequest;
import com.revisia.attempt.dto.ExplanationContextResponse;
import com.revisia.attempt.dto.FailedQuestionResponse;
import com.revisia.attempt.dto.QuizStatisticsResponse;
import com.revisia.attempt.entity.Attempt;
import com.revisia.attempt.entity.AttemptAnswer;
import com.revisia.attempt.exception.AttemptNotFoundException;
import com.revisia.attempt.exception.ExplanationNotAvailableException;
import com.revisia.attempt.exception.InvalidAttemptRequestException;
import com.revisia.attempt.exception.QuestionContextNotFoundException;
import com.revisia.attempt.exception.QuizServiceUnavailableException;
import com.revisia.attempt.repository.AttemptAnswerRepository;
import com.revisia.attempt.repository.AttemptRepository;
import com.revisia.attempt.repository.FailedQuestionProjection;
import com.revisia.attempt.security.AuthenticatedUser;
import com.revisia.attempt.security.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AttemptService {

    private static final int MIN_QUESTIONS = 5;
    private static final int MAX_QUESTIONS = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int FAILED_QUESTION_LIMIT = 5;

    private final AttemptRepository attemptRepository;
    private final AttemptAnswerRepository answerRepository;
    private final QuizClient quizClient;

    public AttemptService(
            AttemptRepository attemptRepository,
            AttemptAnswerRepository answerRepository,
            QuizClient quizClient
    ) {
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.quizClient = quizClient;
    }

    @Transactional
    public AttemptDetailResponse submit(AttemptSubmissionRequest request, AuthenticatedUser student) {
        requireStudent(student);
        if (request == null || request.quizId() == null || request.answers() == null) {
            throw new InvalidAttemptRequestException("A quiz id and a complete answer list are required");
        }
        QuizAnswerKey answerKey = quizClient.fetchAnswerKey(request.quizId());
        validateAnswerKey(answerKey, request.quizId());

        Map<UUID, QuizAnswerKeyQuestion> questionsById = new HashMap<>();
        for (QuizAnswerKeyQuestion question : answerKey.questions()) {
            questionsById.put(question.questionId(), question);
        }

        Map<UUID, AttemptAnswerRequest> submitted = new HashMap<>();
        for (AttemptAnswerRequest answer : request.answers()) {
            if (answer == null || answer.questionId() == null || answer.answerId() == null) {
                throw new InvalidAttemptRequestException("Every answer must reference a question and an answer");
            }
            if (submitted.putIfAbsent(answer.questionId(), answer) != null) {
                throw new InvalidAttemptRequestException("Each question must be answered exactly once");
            }
        }
        if (submitted.size() != questionsById.size()) {
            throw new InvalidAttemptRequestException("All questions must be answered");
        }

        int correctAnswers = 0;
        int position = 0;
        List<ScoredAnswer> scoredAnswers = new ArrayList<>();
        for (QuizAnswerKeyQuestion question : answerKey.questions()) {
            AttemptAnswerRequest submittedAnswer = submitted.get(question.questionId());
            if (submittedAnswer == null) {
                throw new InvalidAttemptRequestException("All questions must be answered");
            }
            QuizAnswerKeyAnswer selected = question.answers().stream()
                    .filter(answer -> answer.answerId().equals(submittedAnswer.answerId()))
                    .findFirst()
                    .orElseThrow(() -> new InvalidAttemptRequestException(
                            "Answer " + submittedAnswer.answerId() + " does not belong to question " + question.questionId()
                    ));
            QuizAnswerKeyAnswer correct = question.answers().stream()
                    .filter(QuizAnswerKeyAnswer::correct)
                    .findFirst()
                    .orElseThrow(() -> new QuizServiceUnavailableException("Quiz answer key is invalid", null));
            boolean isCorrect = selected.correct();
            if (isCorrect) {
                correctAnswers++;
            }
            scoredAnswers.add(new ScoredAnswer(question, selected, correct, position++, isCorrect));
        }

        Attempt attempt = new Attempt(
                UUID.randomUUID(),
                answerKey.quizId(),
                answerKey.courseId(),
                answerKey.ownerId(),
                student.id(),
                truncate(answerKey.title(), 200),
                answerKey.questions().size(),
                correctAnswers,
                percentage(correctAnswers, answerKey.questions().size()),
                Instant.now()
        );
        for (ScoredAnswer scored : scoredAnswers) {
            attempt.addAnswer(new AttemptAnswer(
                    UUID.randomUUID(),
                    attempt,
                    scored.question().questionId(),
                    scored.position(),
                    scored.question().prompt(),
                    scored.selected().answerId(),
                    scored.selected().text(),
                    scored.correct().answerId(),
                    scored.correct().text(),
                    normalizeOptional(scored.question().explanation()),
                    scored.correctAnswer()
            ));
        }

        Attempt saved = attemptRepository.save(attempt);
        return AttemptDetailResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AttemptDetailResponse findAttempt(UUID attemptId, AuthenticatedUser user) {
        Attempt attempt;
        if (user.role() == UserRole.STUDENT) {
            attempt = attemptRepository.findByIdAndStudentId(attemptId, user.id())
                    .orElseThrow(() -> new AttemptNotFoundException(attemptId));
        } else if (user.role() == UserRole.TEACHER) {
            attempt = attemptRepository.findByIdAndQuizOwnerId(attemptId, user.id())
                    .orElseThrow(() -> new AttemptNotFoundException(attemptId));
        } else {
            throw new AccessDeniedException("Access denied");
        }
        return AttemptDetailResponse.from(attempt);
    }

    @Transactional(readOnly = true)
    public AttemptPageResponse findMyAttempts(
            AuthenticatedUser student,
            int page,
            int size,
            UUID quizId
    ) {
        requireStudent(student);
        Pageable pageable = pageable(page, size);
        Page<Attempt> attempts = quizId == null
                ? attemptRepository.findByStudentId(student.id(), pageable)
                : attemptRepository.findByStudentIdAndQuizId(student.id(), quizId, pageable);
        return AttemptPageResponse.from(attempts);
    }

    @Transactional(readOnly = true)
    public AttemptPageResponse findQuizAttempts(
            AuthenticatedUser teacher,
            UUID quizId,
            int page,
            int size
    ) {
        requireTeacher(teacher);
        QuizAnswerKey answerKey = quizClient.fetchAnswerKey(quizId);
        requireQuizOwner(answerKey, teacher);
        return AttemptPageResponse.from(attemptRepository.findByQuizId(quizId, pageable(page, size)));
    }

    @Transactional(readOnly = true)
    public QuizStatisticsResponse statistics(AuthenticatedUser teacher, UUID quizId) {
        requireTeacher(teacher);
        QuizAnswerKey answerKey = quizClient.fetchAnswerKey(quizId);
        requireQuizOwner(answerKey, teacher);

        long attemptCount = attemptRepository.countByQuizId(quizId);
        long studentCount = attemptRepository.countDistinctStudentsByQuizId(quizId);
        BigDecimal averageScore = attemptRepository.averageScoreByQuizId(quizId);
        if (averageScore == null) {
            averageScore = BigDecimal.ZERO;
        }
        averageScore = averageScore.setScale(2, RoundingMode.HALF_UP);

        List<FailedQuestionProjection> failures = answerRepository.findMostFailedQuestions(
                quizId,
                PageRequest.of(0, FAILED_QUESTION_LIMIT)
        );
        List<FailedQuestionResponse> failedQuestions = failures.stream()
                .map(failure -> new FailedQuestionResponse(
                        failure.getQuestionId(),
                        failure.getPrompt(),
                        failure.getFailureCount(),
                        percentage(failure.getFailureCount(), attemptCount)
                ))
                .toList();

        return new QuizStatisticsResponse(
                answerKey.quizId(),
                answerKey.title(),
                attemptCount,
                studentCount,
                averageScore,
                failedQuestions
        );
    }

    @Transactional(readOnly = true)
    public ExplanationContextResponse explanationContext(
            UUID attemptId,
            UUID questionId,
            UUID studentId
    ) {
        AttemptAnswer answer = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)
                .orElseThrow(() -> new QuestionContextNotFoundException(questionId));
        Attempt attempt = answer.getAttempt();
        if (!attempt.getStudentId().equals(studentId)) {
            throw new AttemptNotFoundException(attemptId);
        }
        if (answer.isCorrect()) {
            throw new ExplanationNotAvailableException();
        }
        return new ExplanationContextResponse(
                attempt.getId(),
                attempt.getQuizId(),
                attempt.getCourseId(),
                attempt.getStudentId(),
                attempt.getQuizTitle(),
                answer.getQuestionId(),
                answer.getPrompt(),
                answer.getSelectedAnswerText(),
                answer.getCorrectAnswerText(),
                answer.getExplanation(),
                false
        );
    }

    private void validateAnswerKey(QuizAnswerKey answerKey, UUID requestedQuizId) {
        if (!requestedQuizId.equals(answerKey.quizId())
                || answerKey.courseId() == null
                || answerKey.ownerId() == null
                || answerKey.title() == null
                || answerKey.questions() == null
                || answerKey.questions().size() < MIN_QUESTIONS
                || answerKey.questions().size() > MAX_QUESTIONS) {
            throw new QuizServiceUnavailableException("Quiz answer key is invalid", null);
        }
        Set<UUID> questionIds = new HashSet<>();
        for (QuizAnswerKeyQuestion question : answerKey.questions()) {
            if (question == null
                    || question.questionId() == null
                    || question.prompt() == null
                    || question.answers() == null
                    || question.answers().isEmpty()
                    || !questionIds.add(question.questionId())
                    || question.answers().stream().filter(QuizAnswerKeyAnswer::correct).count() != 1) {
                throw new QuizServiceUnavailableException("Quiz answer key is invalid", null);
            }
            Set<UUID> answerIds = new HashSet<>();
            for (QuizAnswerKeyAnswer answer : question.answers()) {
                if (answer == null
                        || answer.answerId() == null
                        || answer.text() == null
                        || !answerIds.add(answer.answerId())) {
                    throw new QuizServiceUnavailableException("Quiz answer key is invalid", null);
                }
            }
        }
    }

    private void requireStudent(AuthenticatedUser user) {
        if (user.role() != UserRole.STUDENT) {
            throw new AccessDeniedException("Only students can submit attempts");
        }
    }

    private void requireTeacher(AuthenticatedUser user) {
        if (user.role() != UserRole.TEACHER) {
            throw new AccessDeniedException("Only teachers can access quiz statistics");
        }
    }

    private void requireQuizOwner(QuizAnswerKey answerKey, AuthenticatedUser teacher) {
        if (!answerKey.ownerId().equals(teacher.id())) {
            throw new AccessDeniedException("Only the quiz owner can access these attempts");
        }
    }

    private Pageable pageable(int page, int size) {
        if (page < 0) {
            throw new InvalidAttemptRequestException("Page must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidAttemptRequestException("Page size must be between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "submittedAt"));
    }

    private BigDecimal percentage(long value, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(value)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private record ScoredAnswer(
            QuizAnswerKeyQuestion question,
            QuizAnswerKeyAnswer selected,
            QuizAnswerKeyAnswer correct,
            int position,
            boolean correctAnswer
    ) {
    }
}

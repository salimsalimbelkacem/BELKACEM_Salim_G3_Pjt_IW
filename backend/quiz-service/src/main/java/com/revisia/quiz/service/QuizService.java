package com.revisia.quiz.service;

import com.revisia.quiz.dto.AnswerRequest;
import com.revisia.quiz.dto.CreateQuestionRequest;
import com.revisia.quiz.dto.GenerateQuizResponse;
import com.revisia.quiz.dto.GenerationJobResponse;
import com.revisia.quiz.dto.PublicationResponse;
import com.revisia.quiz.dto.QuestionMutationResponse;
import com.revisia.quiz.dto.QuizAnswerKeyResponse;
import com.revisia.quiz.dto.QuizDetailResponse;
import com.revisia.quiz.dto.QuizGenerationRequest;
import com.revisia.quiz.dto.QuizPageResponse;
import com.revisia.quiz.dto.QuizSummaryResponse;
import com.revisia.quiz.dto.StudentQuizResponse;
import com.revisia.quiz.dto.UpdateQuizRequest;
import com.revisia.quiz.entity.Answer;
import com.revisia.quiz.entity.GenerationStatus;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizGenerationJob;
import com.revisia.quiz.entity.QuizStatus;
import com.revisia.quiz.exception.GenerationJobNotFoundException;
import com.revisia.quiz.exception.GenerationQueueUnavailableException;
import com.revisia.quiz.exception.InvalidQuizRequestException;
import com.revisia.quiz.exception.QuestionNotFoundException;
import com.revisia.quiz.exception.QuizConflictException;
import com.revisia.quiz.exception.QuizNotFoundException;
import com.revisia.quiz.messaging.GeneratedAnswerPayload;
import com.revisia.quiz.messaging.GeneratedQuestionPayload;
import com.revisia.quiz.messaging.QuizEventPublisher;
import com.revisia.quiz.messaging.QuizGenerationRequestedEvent;
import com.revisia.quiz.repository.AnswerRepository;
import com.revisia.quiz.repository.QuestionRepository;
import com.revisia.quiz.repository.QuizGenerationJobRepository;
import com.revisia.quiz.repository.QuizRepository;
import com.revisia.quiz.security.AuthenticatedUser;
import com.revisia.quiz.ws.QuizNotification;
import com.revisia.quiz.ws.QuizNotificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class QuizService {

    private static final Logger log = LoggerFactory.getLogger(QuizService.class);
    private static final int MIN_QUESTIONS = 5;
    private static final int MAX_QUESTIONS = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final QuizGenerationJobRepository jobRepository;
    private final QuizQuestionValidator validator;
    private final CourseMetadataClient courseMetadataClient;
    private final QuizEventPublisher eventPublisher;
    private final AiGenerationFallbackClient generationFallbackClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    public QuizService(
            QuizRepository quizRepository,
            QuestionRepository questionRepository,
            AnswerRepository answerRepository,
            QuizGenerationJobRepository jobRepository,
            QuizQuestionValidator validator,
            CourseMetadataClient courseMetadataClient,
            QuizEventPublisher eventPublisher,
            AiGenerationFallbackClient generationFallbackClient,
            ApplicationEventPublisher applicationEventPublisher
    ) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.answerRepository = answerRepository;
        this.jobRepository = jobRepository;
        this.validator = validator;
        this.courseMetadataClient = courseMetadataClient;
        this.eventPublisher = eventPublisher;
        this.generationFallbackClient = generationFallbackClient;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Transactional
    public GenerateQuizResponse requestGeneration(
            UUID courseId,
            QuizGenerationRequest request,
            AuthenticatedUser teacher
    ) {
        validateQuestionCount(request.questionCount());
        CourseMetadata course = courseMetadataClient.fetch(courseId);
        if (!course.ownerId().equals(teacher.id())) {
            throw new AccessDeniedException("Only the course owner can generate a quiz");
        }

        Instant now = Instant.now();
        UUID quizId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        String title = truncate(course.title() + " - Quiz", 200);

        Quiz quiz = new Quiz(
                quizId,
                courseId,
                teacher.id(),
                title,
                "Quiz generated from " + truncate(course.title(), 200),
                request.difficulty(),
                QuizStatus.DRAFT,
                0,
                now,
                now,
                null
        );
        QuizGenerationJob job = new QuizGenerationJob(
                jobId,
                quizId,
                courseId,
                teacher.id(),
                request.difficulty(),
                request.questionCount(),
                GenerationStatus.PENDING,
                null,
                now,
                now
        );
        quizRepository.save(quiz);
        jobRepository.save(job);

        try {
            eventPublisher.publishRequested(new QuizGenerationRequestedEvent(
                    jobId,
                    quizId,
                    courseId,
                    teacher.id(),
                    request.difficulty(),
                    request.questionCount(),
                    now
            ));
        } catch (GenerationQueueUnavailableException queueUnavailable) {
            if (!generationFallbackClient.isEnabled()) {
                throw queueUnavailable;
            }
            try {
                List<GeneratedQuestionPayload> generated = generationFallbackClient.generate(
                        jobId,
                        quizId,
                        courseId,
                        teacher.id(),
                        request.difficulty(),
                        request.questionCount()
                );
                applyGenerationCompleted(jobId, quizId, generated);
                return new GenerateQuizResponse(jobId, quizId, GenerationStatus.COMPLETED);
            } catch (RuntimeException fallbackFailure) {
                log.warn("Synchronous AI fallback failed for job {}: {}", jobId, fallbackFailure.getMessage());
                throw queueUnavailable;
            }
        }

        return new GenerateQuizResponse(jobId, quizId, GenerationStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public QuizPageResponse findPublishedQuizzes(
            int page,
            int size,
            String search,
            com.revisia.quiz.entity.Difficulty difficulty
    ) {
        Pageable pageable = pageable(page, size);
        String normalizedSearch = normalizeSearch(search);
        Page<Quiz> quizzes;
        if (normalizedSearch != null && difficulty != null) {
            quizzes = quizRepository.findByStatusAndTitleContainingIgnoreCaseAndDifficulty(
                    QuizStatus.PUBLISHED,
                    normalizedSearch,
                    difficulty,
                    pageable
            );
        } else if (normalizedSearch != null) {
            quizzes = quizRepository.findByStatusAndTitleContainingIgnoreCase(
                    QuizStatus.PUBLISHED,
                    normalizedSearch,
                    pageable
            );
        } else if (difficulty != null) {
            quizzes = quizRepository.findByStatusAndDifficulty(QuizStatus.PUBLISHED, difficulty, pageable);
        } else {
            quizzes = quizRepository.findByStatus(QuizStatus.PUBLISHED, pageable);
        }
        return QuizPageResponse.from(quizzes.map(QuizSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public QuizPageResponse findMyQuizzes(
            AuthenticatedUser teacher,
            int page,
            int size,
            QuizStatus status
    ) {
        Pageable pageable = pageable(page, size);
        Page<Quiz> quizzes = status == null
                ? quizRepository.findByOwnerId(teacher.id(), pageable)
                : quizRepository.findByOwnerIdAndStatus(teacher.id(), status, pageable);
        return QuizPageResponse.from(quizzes.map(QuizSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public StudentQuizResponse findPublishedQuiz(UUID quizId) {
        Quiz quiz = quizRepository.findByIdAndStatus(quizId, QuizStatus.PUBLISHED)
                .orElseThrow(() -> new QuizNotFoundException(quizId));
        List<Question> questions = questionRepository.findByQuizIdOrderByPositionAsc(quizId);
        return StudentQuizResponse.from(quiz, questions);
    }

    @Transactional(readOnly = true)
    public QuizDetailResponse findMyQuiz(UUID quizId, AuthenticatedUser teacher) {
        Quiz quiz = requireOwned(quizId, teacher);
        return QuizDetailResponse.from(quiz, questionRepository.findByQuizIdOrderByPositionAsc(quizId));
    }

    @Transactional
    public QuizSummaryResponse updateQuiz(UUID quizId, UpdateQuizRequest request, AuthenticatedUser teacher) {
        Quiz quiz = requireOwned(quizId, teacher);
        if (quiz.isPublished()) {
            throw new QuizConflictException("Published quizzes are immutable");
        }
        quiz.updateMetadata(request.title().trim(), normalizeOptional(request.description()), Instant.now());
        quizRepository.save(quiz);
        return QuizSummaryResponse.from(quiz);
    }

    @Transactional
    public QuestionMutationResponse addQuestion(
            UUID quizId,
            CreateQuestionRequest request,
            AuthenticatedUser teacher
    ) {
        Quiz quiz = requireEditableDraft(quizId, teacher);
        if (quiz.getQuestionCount() >= MAX_QUESTIONS) {
            throw new InvalidQuizRequestException("A quiz cannot contain more than 20 questions");
        }
        validator.validateQuestionPayload(request.prompt(), request.explanation(), request.answers());
        List<AnswerDraft> drafts = validator.normalizeAnswers(request.answers());
        Instant now = Instant.now();
        int position = questionRepository.findMaxPosition(quizId) + 1;
        Question question = new Question(
                UUID.randomUUID(),
                quiz,
                request.prompt().trim(),
                normalizeOptional(request.explanation()),
                position,
                now,
                now
        );
        appendAnswers(question, drafts);
        questionRepository.save(question);
        int count = Math.toIntExact(questionRepository.countByQuizId(quizId));
        quiz.setQuestionCount(count);
        quizRepository.save(quiz);
        return new QuestionMutationResponse(question.getId(), quizId, count);
    }

    @Transactional
    public QuestionMutationResponse updateQuestion(
            UUID quizId,
            UUID questionId,
            com.revisia.quiz.dto.QuestionRequest request,
            AuthenticatedUser teacher
    ) {
        Quiz quiz = requireEditableDraft(quizId, teacher);
        Question question = questionRepository.findByIdAndQuizId(questionId, quizId)
                .orElseThrow(() -> new QuestionNotFoundException(questionId));
        validator.validateQuestionPayload(request.prompt(), request.explanation(), request.answers());
        List<AnswerDraft> drafts = validator.normalizeAnswers(request.answers());
        answerRepository.deleteByQuestionId(questionId);
        question.clearAnswers();
        question.updateContent(
                request.prompt().trim(),
                normalizeOptional(request.explanation()),
                Instant.now()
        );
        appendAnswers(question, drafts);
        questionRepository.save(question);
        int count = Math.toIntExact(questionRepository.countByQuizId(quizId));
        quiz.setQuestionCount(count);
        quizRepository.save(quiz);
        return new QuestionMutationResponse(questionId, quizId, count);
    }

    @Transactional
    public QuestionMutationResponse deleteQuestion(UUID quizId, UUID questionId, AuthenticatedUser teacher) {
        Quiz quiz = requireEditableDraft(quizId, teacher);
        Question question = questionRepository.findByIdAndQuizId(questionId, quizId)
                .orElseThrow(() -> new QuestionNotFoundException(questionId));
        questionRepository.delete(question);
        questionRepository.flush();
        int count = Math.toIntExact(questionRepository.countByQuizId(quizId));
        quiz.setQuestionCount(count);
        quizRepository.save(quiz);
        return new QuestionMutationResponse(questionId, quizId, count);
    }

    @Transactional
    public PublicationResponse publishQuiz(UUID quizId, AuthenticatedUser teacher) {
        Quiz quiz = requireOwned(quizId, teacher);
        if (quiz.isPublished()) {
            return PublicationResponse.from(quiz);
        }
        ensureNoPendingGeneration(quizId);
        List<Question> questions = questionRepository.findByQuizIdOrderByPositionAsc(quizId);
        validator.validateForPublish(questions, quiz.getQuestionCount());
        quiz.publish(Instant.now());
        quizRepository.save(quiz);
        return PublicationResponse.from(quiz);
    }

    @Transactional
    public void deleteQuiz(UUID quizId, AuthenticatedUser teacher) {
        Quiz quiz = requireOwned(quizId, teacher);
        if (quiz.isPublished()) {
            throw new QuizConflictException("Published quizzes cannot be deleted");
        }
        ensureNoPendingGeneration(quizId);
        quizRepository.delete(quiz);
    }

    @Transactional(readOnly = true)
    public GenerationJobResponse findGenerationJob(UUID jobId, AuthenticatedUser teacher) {
        QuizGenerationJob job = jobRepository.findByIdAndOwnerId(jobId, teacher.id())
                .orElseThrow(() -> new GenerationJobNotFoundException(jobId));
        return GenerationJobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public QuizAnswerKeyResponse findAnswerKey(UUID quizId) {
        Quiz quiz = quizRepository.findByIdAndStatus(quizId, QuizStatus.PUBLISHED)
                .orElseThrow(() -> new QuizNotFoundException(quizId));
        List<Question> questions = questionRepository.findByQuizIdOrderByPositionAsc(quizId);
        return new QuizAnswerKeyResponse(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getOwnerId(),
                quiz.getTitle(),
                quiz.getQuestionCount(),
                questions.stream().map(com.revisia.quiz.dto.AnswerKeyQuestionResponse::from).toList()
        );
    }

    @Transactional
    public void applyGenerationCompleted(UUID jobId, UUID quizId, List<GeneratedQuestionPayload> generatedQuestions) {
        QuizGenerationJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new GenerationJobNotFoundException(jobId));
        if (job.getStatus() != GenerationStatus.PENDING) {
            return;
        }
        if (!job.getQuizId().equals(quizId)) {
            throw new InvalidQuizRequestException("Generation result quiz does not match the job");
        }
        validateGeneratedQuestions(job, generatedQuestions);
        Quiz quiz = quizRepository.findById(job.getQuizId())
                .orElseThrow(() -> new QuizNotFoundException(job.getQuizId()));
        if (quiz.isPublished()) {
            throw new QuizConflictException("A published quiz cannot receive generated questions");
        }

        Instant now = Instant.now();
        List<Question> questions = new ArrayList<>(generatedQuestions.size());
        int position = 0;
        for (GeneratedQuestionPayload payload : generatedQuestions) {
            List<AnswerRequest> answerRequests = toAnswerRequests(payload);
            validator.validateQuestionPayload(payload.prompt(), payload.explanation(), answerRequests);
            List<AnswerDraft> drafts = validator.normalizeAnswers(answerRequests);
            Question question = new Question(
                    UUID.randomUUID(),
                    quiz,
                    payload.prompt().trim(),
                    normalizeOptional(payload.explanation()),
                    position++,
                    now,
                    now
            );
            appendAnswers(question, drafts);
            questions.add(question);
        }

        questionRepository.saveAll(questions);
        quiz.setQuestionCount(questions.size());
        quizRepository.save(quiz);
        job.complete(now);
        jobRepository.save(job);
        applicationEventPublisher.publishEvent(new QuizNotificationEvent(
                job.getOwnerId(),
                QuizNotification.generationCompleted(jobId, job.getQuizId(), "Quiz draft generated")
        ));
    }

    @Transactional
    public void failGeneration(UUID jobId, UUID quizId, String reason) {
        QuizGenerationJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new GenerationJobNotFoundException(jobId));
        if (job.getStatus() != GenerationStatus.PENDING) {
            return;
        }
        if (quizId != null && !job.getQuizId().equals(quizId)) {
            throw new InvalidQuizRequestException("Generation failure quiz does not match the job");
        }
        String message = truncate(
                reason == null || reason.isBlank() ? "Quiz generation failed" : reason.trim(),
                1000
        );
        job.fail(message, Instant.now());
        jobRepository.save(job);
        applicationEventPublisher.publishEvent(new QuizNotificationEvent(
                job.getOwnerId(),
                QuizNotification.generationFailed(jobId, job.getQuizId(), message)
        ));
    }

    private void validateGeneratedQuestions(
            QuizGenerationJob job,
            List<GeneratedQuestionPayload> generatedQuestions
    ) {
        if (generatedQuestions == null || generatedQuestions.size() != job.getQuestionCount()) {
            throw new InvalidQuizRequestException("The generation result must contain exactly "
                    + job.getQuestionCount() + " questions");
        }
        if (generatedQuestions.size() < MIN_QUESTIONS || generatedQuestions.size() > MAX_QUESTIONS) {
            throw new InvalidQuizRequestException("The generation result must contain between 5 and 20 questions");
        }
    }

    private List<AnswerRequest> toAnswerRequests(GeneratedQuestionPayload payload) {
        if (payload == null || payload.answers() == null) {
            throw new InvalidQuizRequestException("Every generated question must contain answers");
        }
        List<AnswerRequest> answers = new ArrayList<>(payload.answers().size());
        for (GeneratedAnswerPayload answer : payload.answers()) {
            if (answer == null) {
                throw new InvalidQuizRequestException("Generated answers must not be null");
            }
            answers.add(new AnswerRequest(answer.text(), answer.correct()));
        }
        return answers;
    }

    private void appendAnswers(Question question, List<AnswerDraft> drafts) {
        for (AnswerDraft draft : drafts) {
            question.addAnswer(new Answer(
                    UUID.randomUUID(),
                    question,
                    draft.text(),
                    draft.correct(),
                    draft.position()
            ));
        }
    }

    private Quiz requireOwned(UUID quizId, AuthenticatedUser teacher) {
        return quizRepository.findByIdAndOwnerId(quizId, teacher.id())
                .orElseThrow(() -> new QuizNotFoundException(quizId));
    }

    private Quiz requireEditableDraft(UUID quizId, AuthenticatedUser teacher) {
        Quiz quiz = requireOwned(quizId, teacher);
        if (quiz.isPublished()) {
            throw new QuizConflictException("Published quizzes are immutable");
        }
        ensureNoPendingGeneration(quizId);
        return quiz;
    }

    private void ensureNoPendingGeneration(UUID quizId) {
        jobRepository.findByQuizId(quizId)
                .filter(job -> job.getStatus() == GenerationStatus.PENDING)
                .ifPresent(job -> {
                    throw new QuizConflictException("Quiz generation is still pending");
                });
    }

    private void validateQuestionCount(int questionCount) {
        if (questionCount < MIN_QUESTIONS || questionCount > MAX_QUESTIONS) {
            throw new InvalidQuizRequestException("Question count must be between 5 and 20");
        }
    }

    private Pageable pageable(int page, int size) {
        if (page < 0) {
            throw new InvalidQuizRequestException("Page must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidQuizRequestException("Page size must be between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private String normalizeSearch(String search) {
        if (search == null) {
            return null;
        }
        String normalized = search.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > 200) {
            throw new InvalidQuizRequestException("Search query must be at most 200 characters");
        }
        return normalized;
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

}

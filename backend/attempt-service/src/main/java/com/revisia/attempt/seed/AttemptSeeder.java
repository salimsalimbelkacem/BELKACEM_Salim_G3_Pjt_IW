package com.revisia.attempt.seed;

import com.revisia.attempt.entity.Attempt;
import com.revisia.attempt.entity.AttemptAnswer;
import com.revisia.attempt.exception.QuizServiceUnavailableException;
import com.revisia.attempt.repository.AttemptRepository;
import com.revisia.attempt.service.QuizAnswerKey;
import com.revisia.attempt.service.QuizAnswerKeyAnswer;
import com.revisia.attempt.service.QuizAnswerKeyQuestion;
import com.revisia.attempt.service.QuizClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AttemptSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AttemptSeeder.class);

    private static final int[] PUBLISHED_QUIZZES = {1, 2, 3, 5, 6, 8, 9};
    private static final int STUDENT_COUNT = 30;
    private static final int ATTEMPT_COUNT = 60;

    private final AttemptRepository attempts;
    private final QuizClient quizClient;

    public AttemptSeeder(AttemptRepository attempts, QuizClient quizClient) {
        this.attempts = attempts;
        this.quizClient = quizClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (attempts.count() > 0) {
            log.info("Attempt seed skipped: attempts already exist");
            return;
        }
        Map<Integer, QuizAnswerKey> answerKeys = new HashMap<>();
        for (int quizNumber : PUBLISHED_QUIZZES) {
            answerKeys.put(quizNumber, fetchWithRetry(SeedIds.id("quiz", quizNumber)));
        }

        Instant now = Instant.now();
        List<Attempt> seeds = new ArrayList<>(ATTEMPT_COUNT);
        for (int attemptNumber = 1; attemptNumber <= ATTEMPT_COUNT; attemptNumber++) {
            int quizNumber = PUBLISHED_QUIZZES[(attemptNumber - 1) % PUBLISHED_QUIZZES.length];
            int studentNumber = ((attemptNumber - 1) % STUDENT_COUNT) + 1;
            QuizAnswerKey answerKey = answerKeys.get(quizNumber);
            Random random = new Random(10_000L + attemptNumber);
            double accuracy = 0.35 + (studentNumber % 6) * 0.1;
            int correctAnswers = 0;
            int position = 0;
            List<SeedDetail> details = new ArrayList<>();
            for (QuizAnswerKeyQuestion question : answerKey.questions()) {
                QuizAnswerKeyAnswer correct = question.answers().stream()
                        .filter(QuizAnswerKeyAnswer::correct)
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("Seed answer key has no correct answer"));
                boolean isCorrect = random.nextDouble() < accuracy;
                QuizAnswerKeyAnswer selected = isCorrect
                        ? correct
                        : randomIncorrect(question, random);
                if (isCorrect) {
                    correctAnswers++;
                }
                details.add(new SeedDetail(question, selected, correct, position++, isCorrect));
            }
            Attempt attempt = new Attempt(
                    SeedIds.id("attempt", attemptNumber),
                    answerKey.quizId(),
                    answerKey.courseId(),
                    answerKey.ownerId(),
                    SeedIds.id("student", studentNumber),
                    truncate(answerKey.title(), 200),
                    answerKey.questions().size(),
                    correctAnswers,
                    percentage(correctAnswers, answerKey.questions().size()),
                    now.minus(Duration.ofHours(6L * attemptNumber))
            );
            for (SeedDetail detail : details) {
                attempt.addAnswer(new AttemptAnswer(
                        UUID.randomUUID(),
                        attempt,
                        detail.question().questionId(),
                        detail.position(),
                        detail.question().prompt(),
                        detail.selected().answerId(),
                        detail.selected().text(),
                        detail.correct().answerId(),
                        detail.correct().text(),
                        detail.question().explanation(),
                        detail.correctAnswer()
                ));
            }
            seeds.add(attempt);
        }
        attempts.saveAll(seeds);
        log.info("Attempt seed completed: {} attempt(s) created", seeds.size());
    }

    private QuizAnswerKeyAnswer randomIncorrect(QuizAnswerKeyQuestion question, Random random) {
        List<QuizAnswerKeyAnswer> incorrect = question.answers().stream()
                .filter(answer -> !answer.correct())
                .toList();
        if (incorrect.isEmpty()) {
            throw new IllegalStateException("Seed answer key has no incorrect answer");
        }
        return incorrect.get(random.nextInt(incorrect.size()));
    }

    private QuizAnswerKey fetchWithRetry(UUID quizId) {
        QuizServiceUnavailableException last = null;
        for (int attempt = 1; attempt <= 20; attempt++) {
            try {
                return quizClient.fetchAnswerKey(quizId);
            } catch (QuizServiceUnavailableException ex) {
                last = ex;
                log.info("Waiting for quiz-service before attempt seed ({}/20)", attempt);
                try {
                    Thread.sleep(3_000L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Attempt seed interrupted", interrupted);
                }
            }
        }
        throw new IllegalStateException("Unable to seed attempts: quiz-service was unavailable", last);
    }

    private BigDecimal percentage(int value, int total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(value)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private record SeedDetail(
            QuizAnswerKeyQuestion question,
            QuizAnswerKeyAnswer selected,
            QuizAnswerKeyAnswer correct,
            int position,
            boolean correctAnswer
    ) {
    }
}

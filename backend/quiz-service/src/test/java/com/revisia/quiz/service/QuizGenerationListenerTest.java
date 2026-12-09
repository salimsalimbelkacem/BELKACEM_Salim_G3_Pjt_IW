package com.revisia.quiz.service;

import com.revisia.quiz.exception.InvalidQuizRequestException;
import com.revisia.quiz.messaging.GeneratedQuestionPayload;
import com.revisia.quiz.messaging.QuizGenerationCompletedEvent;
import com.revisia.quiz.messaging.QuizGenerationFailedEvent;
import com.revisia.quiz.messaging.QuizGenerationListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class QuizGenerationListenerTest {

    @Mock
    private QuizService quizService;

    private QuizGenerationListener listener;

    @BeforeEach
    void setUp() {
        listener = new QuizGenerationListener(quizService);
    }

    @Test
    void delegatesSuccessfulGeneration() {
        UUID jobId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        List<GeneratedQuestionPayload> questions = List.of();
        QuizGenerationCompletedEvent event = new QuizGenerationCompletedEvent(jobId, quizId, questions);

        listener.onGenerationCompleted(event);

        verify(quizService).applyGenerationCompleted(jobId, quizId, questions);
    }

    @Test
    void marksJobFailedWhenGeneratedPayloadIsRejected() {
        UUID jobId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        QuizGenerationCompletedEvent event = new QuizGenerationCompletedEvent(jobId, quizId, List.of());
        doThrow(new InvalidQuizRequestException("bad payload"))
                .when(quizService).applyGenerationCompleted(eq(jobId), eq(quizId), anyList());

        listener.onGenerationCompleted(event);

        verify(quizService).failGeneration(jobId, null, "bad payload");
    }

    @Test
    void delegatesGenerationFailure() {
        UUID jobId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        QuizGenerationFailedEvent event = new QuizGenerationFailedEvent(jobId, quizId, "AI unavailable");

        listener.onGenerationFailed(event);

        verify(quizService).failGeneration(jobId, quizId, "AI unavailable");
    }
}

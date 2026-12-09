package com.revisia.attempt.repository;

import com.revisia.attempt.entity.AttemptAnswer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, UUID> {

    Optional<AttemptAnswer> findByAttemptIdAndQuestionId(UUID attemptId, UUID questionId);

    @Query("""
            select answer.questionId as questionId,
                   answer.prompt as prompt,
                   count(answer) as failureCount
            from AttemptAnswer answer
            where answer.attempt.quizId = :quizId and answer.correct = false
            group by answer.questionId, answer.prompt
            order by count(answer) desc, answer.questionId asc
            """)
    List<FailedQuestionProjection> findMostFailedQuestions(@Param("quizId") UUID quizId, Pageable pageable);
}

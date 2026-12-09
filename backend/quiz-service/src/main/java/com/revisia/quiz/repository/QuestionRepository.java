package com.revisia.quiz.repository;

import com.revisia.quiz.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    List<Question> findByQuizIdOrderByPositionAsc(UUID quizId);

    Optional<Question> findByIdAndQuizId(UUID id, UUID quizId);

    long countByQuizId(UUID quizId);

    @Query("select coalesce(max(q.position), -1) from Question q where q.quiz.id = :quizId")
    int findMaxPosition(@Param("quizId") UUID quizId);
}

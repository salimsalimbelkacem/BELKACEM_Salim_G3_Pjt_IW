package com.revisia.quiz.repository;

import com.revisia.quiz.entity.QuizGenerationJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QuizGenerationJobRepository extends JpaRepository<QuizGenerationJob, UUID> {

    Optional<QuizGenerationJob> findByIdAndOwnerId(UUID id, UUID ownerId);

    Optional<QuizGenerationJob> findByQuizId(UUID quizId);
}

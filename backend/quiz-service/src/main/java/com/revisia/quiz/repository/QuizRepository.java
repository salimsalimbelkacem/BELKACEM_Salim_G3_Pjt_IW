package com.revisia.quiz.repository;

import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QuizRepository extends JpaRepository<Quiz, UUID> {

    Page<Quiz> findByStatus(QuizStatus status, Pageable pageable);

    Page<Quiz> findByStatusAndTitleContainingIgnoreCase(QuizStatus status, String title, Pageable pageable);

    Page<Quiz> findByStatusAndDifficulty(QuizStatus status, Difficulty difficulty, Pageable pageable);

    Page<Quiz> findByStatusAndTitleContainingIgnoreCaseAndDifficulty(
            QuizStatus status,
            String title,
            Difficulty difficulty,
            Pageable pageable
    );

    Page<Quiz> findByOwnerId(UUID ownerId, Pageable pageable);

    Page<Quiz> findByOwnerIdAndStatus(UUID ownerId, QuizStatus status, Pageable pageable);

    Optional<Quiz> findByIdAndOwnerId(UUID id, UUID ownerId);

    Optional<Quiz> findByIdAndStatus(UUID id, QuizStatus status);

    Optional<Quiz> findByCourseIdAndOwnerId(UUID courseId, UUID ownerId);
}

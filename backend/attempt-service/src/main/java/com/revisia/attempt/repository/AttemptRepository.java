package com.revisia.attempt.repository;

import com.revisia.attempt.entity.Attempt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface AttemptRepository extends JpaRepository<Attempt, UUID> {

    Page<Attempt> findByStudentId(UUID studentId, Pageable pageable);

    Page<Attempt> findByStudentIdAndQuizId(UUID studentId, UUID quizId, Pageable pageable);

    Page<Attempt> findByQuizId(UUID quizId, Pageable pageable);

    Optional<Attempt> findByIdAndStudentId(UUID id, UUID studentId);

    Optional<Attempt> findByIdAndQuizOwnerId(UUID id, UUID quizOwnerId);

    long countByQuizId(UUID quizId);

    @Query("select count(distinct a.studentId) from Attempt a where a.quizId = :quizId")
    long countDistinctStudentsByQuizId(@Param("quizId") UUID quizId);

    @Query("select coalesce(avg(a.score), 0) from Attempt a where a.quizId = :quizId")
    BigDecimal averageScoreByQuizId(@Param("quizId") UUID quizId);
}

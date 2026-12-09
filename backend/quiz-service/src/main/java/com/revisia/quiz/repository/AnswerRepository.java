package com.revisia.quiz.repository;

import com.revisia.quiz.entity.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

    @Modifying(flushAutomatically = true)
    @Query("delete from Answer a where a.question.id = :questionId")
    int deleteByQuestionId(@Param("questionId") UUID questionId);
}

package com.revisia.quiz.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record QuizPageResponse(
        List<QuizSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static QuizPageResponse from(Page<QuizSummaryResponse> page) {
        return new QuizPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}

package com.revisia.attempt.dto;

import com.revisia.attempt.entity.Attempt;
import org.springframework.data.domain.Page;

import java.util.List;

public record AttemptPageResponse(
        List<AttemptSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static AttemptPageResponse from(Page<Attempt> attempts) {
        return new AttemptPageResponse(
                attempts.getContent().stream().map(AttemptSummaryResponse::from).toList(),
                attempts.getNumber(),
                attempts.getSize(),
                attempts.getTotalElements(),
                attempts.getTotalPages()
        );
    }
}

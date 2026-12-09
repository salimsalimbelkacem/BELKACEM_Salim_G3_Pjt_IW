package com.revisia.ai.client;

import java.util.UUID;

public record CourseText(
        UUID courseId,
        UUID ownerId,
        String title,
        int pageCount,
        String text
) {
}

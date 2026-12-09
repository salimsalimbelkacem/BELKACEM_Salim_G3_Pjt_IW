package com.revisia.quiz.service;

import java.util.UUID;

public record CourseMetadata(UUID id, UUID ownerId, String title) {
}

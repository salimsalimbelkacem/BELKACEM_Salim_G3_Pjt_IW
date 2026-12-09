package com.revisia.quiz.ws;

import java.util.UUID;

public record QuizNotificationEvent(UUID ownerId, QuizNotification notification) {
}

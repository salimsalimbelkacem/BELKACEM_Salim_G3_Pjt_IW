package com.revisia.quiz.security;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, String name, UserRole role) {
}

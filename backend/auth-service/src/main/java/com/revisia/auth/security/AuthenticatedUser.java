package com.revisia.auth.security;

import com.revisia.auth.entity.UserRole;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, String name, UserRole role) {
}

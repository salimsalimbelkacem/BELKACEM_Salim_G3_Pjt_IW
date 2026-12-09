package com.revisia.auth.controller;

import com.revisia.auth.dto.UserResponse;
import com.revisia.auth.entity.UserRole;
import com.revisia.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/internal/users")
@PreAuthorize("hasRole('INTERNAL')")
@Tag(name = "Internal users")
public class InternalUserController {

    private final AuthService authService;

    public InternalUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    @Operation(summary = "List users, optionally filtered by role")
    public List<UserResponse> listUsers(@RequestParam(required = false) UserRole role) {
        return authService.findUsers(role);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user by id")
    public UserResponse getUser(@PathVariable UUID id) {
        return authService.findUser(id);
    }
}

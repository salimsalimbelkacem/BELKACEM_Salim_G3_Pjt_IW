package com.revisia.auth.service;

import com.revisia.auth.dto.AuthResponse;
import com.revisia.auth.dto.LoginRequest;
import com.revisia.auth.dto.RegisterRequest;
import com.revisia.auth.dto.UserResponse;
import com.revisia.auth.entity.UserAccount;
import com.revisia.auth.entity.UserRole;
import com.revisia.auth.exception.EmailAlreadyExistsException;
import com.revisia.auth.exception.InvalidCredentialsException;
import com.revisia.auth.exception.UserNotFoundException;
import com.revisia.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException(email);
        }
        UserAccount user = new UserAccount(
                UUID.randomUUID(),
                email,
                passwordEncoder.encode(request.password()),
                request.firstName().trim(),
                request.lastName().trim(),
                UserRole.STUDENT,
                Instant.now()
        );
        return UserResponse.from(users.save(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        UserAccount user = users.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        JwtService.IssuedToken issuedToken = jwtService.issue(user);
        return new AuthResponse(issuedToken.token(), "Bearer", issuedToken.expiresInSeconds(), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID id) {
        return UserResponse.from(findById(id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findUsers(UserRole role) {
        List<UserAccount> accounts = role == null
                ? users.findAllByOrderByRoleAscLastNameAscFirstNameAsc()
                : users.findByRoleOrderByLastNameAscFirstNameAsc(role);
        return accounts.stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findUser(UUID id) {
        return UserResponse.from(findById(id));
    }

    private UserAccount findById(UUID id) {
        return users.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

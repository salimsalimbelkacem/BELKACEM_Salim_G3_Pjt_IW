package com.revisia.auth.service;

import com.revisia.auth.dto.AuthResponse;
import com.revisia.auth.dto.LoginRequest;
import com.revisia.auth.dto.RegisterRequest;
import com.revisia.auth.dto.UserResponse;
import com.revisia.auth.entity.UserAccount;
import com.revisia.auth.entity.UserRole;
import com.revisia.auth.exception.EmailAlreadyExistsException;
import com.revisia.auth.exception.InvalidCredentialsException;
import com.revisia.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerNormalizesEmailAndCreatesStudent() {
        when(users.existsByEmailIgnoreCase("ada@revisia.local")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded-password");
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(new RegisterRequest(
                " Ada@RevisIA.local ",
                "Password123!",
                " Ada ",
                " Lovelace "
        ));

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).save(captor.capture());
        UserAccount saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("ada@revisia.local");
        assertThat(saved.getFirstName()).isEqualTo("Ada");
        assertThat(saved.getLastName()).isEqualTo("Lovelace");
        assertThat(saved.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(saved.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(response.email()).isEqualTo("ada@revisia.local");
        assertThat(response.role()).isEqualTo(UserRole.STUDENT);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("ada@revisia.local")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "ada@revisia.local",
                "Password123!",
                "Ada",
                "Lovelace"
        ))).isInstanceOf(EmailAlreadyExistsException.class);

        verify(users, never()).save(any(UserAccount.class));
    }

    @Test
    void loginIssuesTokenForValidCredentials() {
        UserAccount user = user("student1@revisia.local", UserRole.STUDENT);
        when(users.findByEmailIgnoreCase("student1@revisia.local")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Student123!", user.getPasswordHash())).thenReturn(true);
        when(jwtService.issue(user)).thenReturn(new JwtService.IssuedToken("signed-token", 28800));

        AuthResponse response = authService.login(new LoginRequest(" STUDENT1@revisia.local ", "Student123!"));

        assertThat(response.token()).isEqualTo("signed-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(28800);
        assertThat(response.user().id()).isEqualTo(user.getId());
        assertThat(response.user().role()).isEqualTo(UserRole.STUDENT);
    }

    @Test
    void loginRejectsInvalidPassword() {
        UserAccount user = user("student1@revisia.local", UserRole.STUDENT);
        when(users.findByEmailIgnoreCase("student1@revisia.local")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPassword!", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("student1@revisia.local", "WrongPassword!")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(jwtService, never()).issue(any(UserAccount.class));
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(users.findByEmailIgnoreCase("missing@revisia.local")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@revisia.local", "Student123!")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordEncoder, never()).matches(any(String.class), any(String.class));
    }

    @Test
    void findUsersFiltersByRole() {
        UserAccount student = user("student1@revisia.local", UserRole.STUDENT);
        when(users.findByRoleOrderByLastNameAscFirstNameAsc(UserRole.STUDENT)).thenReturn(List.of(student));

        List<UserResponse> responses = authService.findUsers(UserRole.STUDENT);

        assertThat(responses).hasSize(1);
        assertThat(responses.getFirst().email()).isEqualTo("student1@revisia.local");
    }

    private UserAccount user(String email, UserRole role) {
        return new UserAccount(
                UUID.randomUUID(),
                email,
                "encoded-password",
                "Lina",
                "Haddad",
                role,
                Instant.now()
        );
    }
}

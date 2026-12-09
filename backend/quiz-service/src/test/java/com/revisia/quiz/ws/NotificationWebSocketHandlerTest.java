package com.revisia.quiz.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revisia.quiz.entity.GenerationStatus;
import com.revisia.quiz.security.AuthenticatedUser;
import com.revisia.quiz.security.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketHandlerTest {

    @Mock
    private WebSocketSession session;

    @Mock
    private Authentication authentication;

    private NotificationWebSocketHandler handler;

    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(ownerId, "teacher@revisia.local", "Teacher", UserRole.TEACHER);
        when(session.getPrincipal()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(user);
        handler = new NotificationWebSocketHandler(new ObjectMapper().findAndRegisterModules());
        handler.afterConnectionEstablished(session);
    }

    @Test
    void sendsNotificationToConnectedOwner() throws Exception {
        when(session.isOpen()).thenReturn(true);
        QuizNotification notification = new QuizNotification(
                "QUIZ_GENERATION_COMPLETED",
                UUID.randomUUID(),
                UUID.randomUUID(),
                GenerationStatus.COMPLETED,
                "Quiz draft generated",
                Instant.now()
        );

        handler.send(ownerId, notification);

        ArgumentCaptor<TextMessage> messageCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(messageCaptor.capture());
        assertThat(messageCaptor.getValue().getPayload())
                .contains("\"type\":\"QUIZ_GENERATION_COMPLETED\"")
                .contains("\"quizId\"");
    }

    @Test
    void respondsToPingWithPong() throws Exception {
        handler.handleTextMessage(session, new TextMessage("ping"));

        ArgumentCaptor<TextMessage> messageCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(messageCaptor.capture());
        assertThat(messageCaptor.getValue().getPayload()).isEqualTo("pong");
    }
}

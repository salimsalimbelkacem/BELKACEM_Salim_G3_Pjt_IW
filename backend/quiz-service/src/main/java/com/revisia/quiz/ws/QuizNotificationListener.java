package com.revisia.quiz.ws;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class QuizNotificationListener {

    private final NotificationWebSocketHandler handler;

    public QuizNotificationListener(NotificationWebSocketHandler handler) {
        this.handler = handler;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotification(QuizNotificationEvent event) {
        handler.send(event.ownerId(), event.notification());
    }
}

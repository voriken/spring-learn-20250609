package com.example.demo.model.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.example.demo.model.dto.Notification;
import com.example.demo.model.dto.SeatMessage;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RealtimeNotifier {
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener
    public void sendSeats(SeatMessage message) {
        messaging.convertAndSend("/topic/seats", message);
    }

    @TransactionalEventListener
    public void sendNotification(Notification notification) {
        messaging.convertAndSendToUser(notification.to(), "/queue/notifications", notification);
    }
}

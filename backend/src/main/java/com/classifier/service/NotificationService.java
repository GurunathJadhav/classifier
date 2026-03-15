package com.classifier.service;

import com.classifier.dto.DocumentResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    @Value("${app.websocket.topic:/topic/results}")
    private String topic;

    public void pushResult(DocumentResult result) {
        messagingTemplate.convertAndSend(topic, result);
    }
}

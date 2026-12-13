package com.chatapp.chatapp.notification.dto;

import java.time.Instant;

public record NotificationResponse(
        String event,
        String conversationId,
        String conversationType,
        String conversationName,
        String messageId,
        String senderId,
        String senderName,
        String senderAvatar,
        String messageType,
        String content,
        Instant createdAt
) {
}
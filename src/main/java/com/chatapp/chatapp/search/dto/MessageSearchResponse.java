package com.chatapp.chatapp.search.dto;

import java.time.Instant;

public record MessageSearchResponse(
        String messageId,
        String conversationId,
        String conversationName,
        String senderId,
        String senderUsername,
        String senderAvatar,
        String type,
        String content,
        Instant createdAt
) {
}
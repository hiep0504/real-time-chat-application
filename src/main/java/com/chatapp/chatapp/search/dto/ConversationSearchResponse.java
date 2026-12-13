package com.chatapp.chatapp.search.dto;

import java.time.Instant;

public record ConversationSearchResponse(
        String conversationId,
        String type,
        String name,
        String avatar,
        String otherUserId,
        int memberCount,
        Instant updatedAt
) {
}
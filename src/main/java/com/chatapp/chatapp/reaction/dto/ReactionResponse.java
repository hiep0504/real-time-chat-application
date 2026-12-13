package com.chatapp.chatapp.reaction.dto;

import com.chatapp.chatapp.reaction.ReactionType;

import java.time.Instant;

public record ReactionResponse(

        String id,

        String messageId,

        String conversationId,

        String userId,

        String username,

        String avatar,

        ReactionType type,

        Instant createdAt,

        Instant updatedAt

) {
}
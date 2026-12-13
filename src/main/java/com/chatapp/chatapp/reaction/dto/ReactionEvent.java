package com.chatapp.chatapp.reaction.dto;

import com.chatapp.chatapp.reaction.ReactionType;

import java.time.Instant;

public record ReactionEvent(

        String event,

        String conversationId,

        String messageId,

        String userId,

        ReactionType type,

        Instant timestamp

) {
}
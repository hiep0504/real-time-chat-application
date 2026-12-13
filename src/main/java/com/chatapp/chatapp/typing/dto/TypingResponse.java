package com.chatapp.chatapp.typing.dto;

public record TypingResponse(
        String conversationId,
        String userId,
        String username,
        boolean typing
) {
}
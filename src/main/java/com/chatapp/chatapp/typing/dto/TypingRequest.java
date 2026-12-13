package com.chatapp.chatapp.typing.dto;

public record TypingRequest(
        String conversationId,
        boolean typing
) {
}
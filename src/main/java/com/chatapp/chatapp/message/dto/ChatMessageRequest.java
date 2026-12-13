package com.chatapp.chatapp.message.dto;

public record ChatMessageRequest(
        String conversationId,
        String content,
        String replyToMessageId
) {

    public ChatMessageRequest(
            String conversationId,
            String content
    ) {
        this(conversationId, content, null);
    }
}
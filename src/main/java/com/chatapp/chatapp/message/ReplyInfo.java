package com.chatapp.chatapp.message;

public record ReplyInfo(
        String messageId,
        String senderId,
        String senderName,
        String type,
        String content,
        boolean deleted
) {

    public ReplyInfo(
            String messageId,
            String senderId,
            String senderName,
            String type,
            String content
    ) {
        this(
                messageId,
                senderId,
                senderName,
                type,
                content,
                false
        );
    }
}
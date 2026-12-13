package com.chatapp.chatapp.conversation.dto;

import com.chatapp.chatapp.conversation.Conversation;

public record ConversationResponse(
        Conversation conversation,
        long unreadCount
) {
}
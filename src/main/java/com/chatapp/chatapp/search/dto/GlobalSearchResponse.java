package com.chatapp.chatapp.search.dto;

public record GlobalSearchResponse(
        String keyword,
        SearchResponse<UserSearchResponse> users,
        SearchResponse<MessageSearchResponse> messages,
        SearchResponse<ConversationSearchResponse> conversations
) {
}
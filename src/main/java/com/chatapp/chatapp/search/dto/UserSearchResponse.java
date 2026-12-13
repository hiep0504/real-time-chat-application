package com.chatapp.chatapp.search.dto;

public record UserSearchResponse(
        String userId,
        String username,
        String avatar,
        String friendshipId,
        String friendshipStatus,
        boolean isFriend,
        boolean canSendRequest
) {
}
package com.chatapp.chatapp.friendship.dto;

import java.time.Instant;

public record FriendResponse(
        String friendshipId,
        String userId,
        String username,
        String avatar,
        boolean online,
        Instant lastSeen,
        Instant friendsSince
) {
}
package com.chatapp.chatapp.friendship.dto;

import com.chatapp.chatapp.friendship.FriendshipStatus;

import java.time.Instant;

public record FriendshipResponse(
        String id,

        String requesterId,
        String requesterUsername,
        String requesterAvatar,

        String receiverId,
        String receiverUsername,
        String receiverAvatar,

        FriendshipStatus status,

        Instant createdAt,
        Instant updatedAt,
        Instant acceptedAt
) {
}
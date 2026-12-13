package com.chatapp.chatapp.friendship.dto;

import com.chatapp.chatapp.friendship.FriendshipStatus;

import java.time.Instant;

public record FriendshipEvent(
        String event,
        String friendshipId,
        String requesterId,
        String receiverId,
        String actorId,
        FriendshipStatus status,
        Instant timestamp
) {
}
package com.chatapp.chatapp.block.dto;

import java.time.Instant;

public record BlockResponse(
        String id,
        String blockedId,
        String username,
        String avatar,
        Instant createdAt
) {
}
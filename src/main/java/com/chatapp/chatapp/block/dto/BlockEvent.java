package com.chatapp.chatapp.block.dto;

import java.time.Instant;

public record BlockEvent(
        String event,
        String userId,
        boolean blockedByMe,
        boolean canInteract,
        Instant timestamp
) {
}
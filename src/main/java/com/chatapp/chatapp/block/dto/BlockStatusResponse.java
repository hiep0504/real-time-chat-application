package com.chatapp.chatapp.block.dto;

public record BlockStatusResponse(
        String userId,
        boolean blockedByMe,
        boolean canInteract
) {
}
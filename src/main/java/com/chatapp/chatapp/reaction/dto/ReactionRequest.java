package com.chatapp.chatapp.reaction.dto;

import com.chatapp.chatapp.reaction.ReactionType;

public record ReactionRequest(
        ReactionType type
) {
}
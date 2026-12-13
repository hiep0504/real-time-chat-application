package com.chatapp.chatapp.reaction;

import com.chatapp.chatapp.reaction.dto.ReactionRequest;
import com.chatapp.chatapp.reaction.dto.ReactionResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages/{messageId}/reactions")
public class ReactionController {

    private final ReactionService reactionService;

    public ReactionController(
            ReactionService reactionService
    ) {
        this.reactionService = reactionService;
    }

    // ========================================
    // 1. ADD OR UPDATE REACTION
    // ========================================

    @PutMapping
    public ResponseEntity<ReactionResponse> addOrUpdateReaction(
            @PathVariable String messageId,
            @RequestBody ReactionRequest request,
            Authentication authentication
    ) {

        ReactionResponse response =
                reactionService.addOrUpdateReaction(
                        authentication.getName(),
                        messageId,
                        request
                );

        return ResponseEntity.ok(response);
    }

    // ========================================
    // 2. REMOVE REACTION
    // ========================================

    @DeleteMapping
    public ResponseEntity<Void> removeReaction(
            @PathVariable String messageId,
            Authentication authentication
    ) {

        reactionService.removeReaction(
                authentication.getName(),
                messageId
        );

        return ResponseEntity.noContent().build();
    }

    // ========================================
    // 3. GET REACTIONS
    // ========================================

    @GetMapping
    public ResponseEntity<List<ReactionResponse>> getReactions(
            @PathVariable String messageId,
            Authentication authentication
    ) {

        List<ReactionResponse> reactions =
                reactionService.getReactions(
                        authentication.getName(),
                        messageId
                );

        return ResponseEntity.ok(reactions);
    }
}
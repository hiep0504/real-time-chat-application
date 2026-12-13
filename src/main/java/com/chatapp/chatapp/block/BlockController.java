package com.chatapp.chatapp.block;

import com.chatapp.chatapp.block.dto.BlockRequest;
import com.chatapp.chatapp.block.dto.BlockResponse;
import com.chatapp.chatapp.block.dto.BlockStatusResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/blocks")
public class BlockController {

    private final BlockService blockService;

    public BlockController(BlockService blockService) {
        this.blockService = blockService;
    }

    // ==========================================
    // 1. BLOCK USER
    // ==========================================

    @PostMapping
    public ResponseEntity<BlockResponse> blockUser(
            Authentication authentication,
            @RequestBody BlockRequest request
    ) {
        BlockResponse response = blockService.blockUser(
                authentication.getName(),
                request.blockedId()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // ==========================================
    // 2. UNBLOCK USER
    // ==========================================

    @DeleteMapping("/{userId}")
    public ResponseEntity<BlockStatusResponse> unblockUser(
            Authentication authentication,
            @PathVariable String userId
    ) {
        BlockStatusResponse response =
                blockService.unblockUser(
                        authentication.getName(),
                        userId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 3. GET BLOCKED USERS
    // ==========================================

    @GetMapping
    public ResponseEntity<List<BlockResponse>> getBlockedUsers(
            Authentication authentication
    ) {
        List<BlockResponse> responses =
                blockService.getBlockedUsers(
                        authentication.getName()
                );

        return ResponseEntity.ok(responses);
    }

    // ==========================================
    // 4. GET BLOCK STATUS
    // ==========================================

    @GetMapping("/status/{userId}")
    public ResponseEntity<BlockStatusResponse> getBlockStatus(
            Authentication authentication,
            @PathVariable String userId
    ) {
        BlockStatusResponse response =
                blockService.getBlockStatus(
                        authentication.getName(),
                        userId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 5. COUNT BLOCKED USERS
    // ==========================================

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> countBlockedUsers(
            Authentication authentication
    ) {
        long count = blockService.countBlockedUsers(
                authentication.getName()
        );

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }
}
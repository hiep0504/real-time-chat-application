package com.chatapp.chatapp.block;

import com.chatapp.chatapp.block.dto.BlockEvent;
import com.chatapp.chatapp.block.dto.BlockResponse;
import com.chatapp.chatapp.block.dto.BlockStatusResponse;
import com.chatapp.chatapp.friendship.FriendshipService;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BlockService {

    private final BlockRepository blockRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final FriendshipService friendshipService;

    public BlockService(
            BlockRepository blockRepository,
            UserRepository userRepository,
            SimpMessagingTemplate messagingTemplate,
            FriendshipService friendshipService) {
        this.blockRepository = blockRepository;
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
        this.friendshipService = friendshipService;
    }

    // ==========================================
    // 1. BLOCK USER
    // ==========================================

    public BlockResponse blockUser(
            String currentUserEmail,
            String blockedId) {
        User currentUser = getCurrentUser(currentUserEmail);

        validateTargetUser(currentUser.getId(), blockedId);

        User blockedUser = getUserById(blockedId);

        // Kiểm tra đã chặn trước đó chưa
        if (blockRepository.existsByBlockerIdAndBlockedId(
                currentUser.getId(),
                blockedId)) {
            throw new IllegalArgumentException(
                    "User is already blocked");
        }

        UserBlock block = new UserBlock(
                currentUser.getId(),
                blockedId);

        UserBlock savedBlock;

        try {
            savedBlock = blockRepository.insert(block);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException(
                    "User is already blocked");
        }

        friendshipService.removeFriendshipOnBlock(
                currentUser.getId(),
                blockedId);

        publishBlockEvents(
                "USER_BLOCKED",
                currentUser,
                blockedUser,
                true);

        return toBlockResponse(savedBlock, blockedUser);
    }

    // ==========================================
    // 2. UNBLOCK USER
    // ==========================================

    public BlockStatusResponse unblockUser(
            String currentUserEmail,
            String blockedId) {
        User currentUser = getCurrentUser(currentUserEmail);

        validateTargetUser(currentUser.getId(), blockedId);

        User blockedUser = getUserById(blockedId);

        long deletedCount = blockRepository.deleteByBlockerIdAndBlockedId(
                currentUser.getId(),
                blockedId);

        if (deletedCount == 0) {
            throw new IllegalArgumentException(
                    "User is not blocked");
        }

        boolean canInteract = !isBlockedBetween(
                currentUser.getId(),
                blockedId);

        publishBlockEvents(
                "USER_UNBLOCKED",
                currentUser,
                blockedUser,
                false);

        return new BlockStatusResponse(
                blockedId,
                false,
                canInteract);
    }

    // ==========================================
    // 3. GET BLOCKED USERS
    // ==========================================

    public List<BlockResponse> getBlockedUsers(
            String currentUserEmail) {
        User currentUser = getCurrentUser(currentUserEmail);

        List<UserBlock> blocks = blockRepository
                .findByBlockerIdOrderByCreatedAtDesc(
                        currentUser.getId());

        if (blocks.isEmpty()) {
            return List.of();
        }

        List<String> blockedIds = blocks.stream()
                .map(UserBlock::getBlockedId)
                .distinct()
                .toList();

        // Bulk query để tránh N+1 query
        Map<String, User> userMap = new HashMap<>();

        userRepository.findAllById(blockedIds)
                .forEach(user -> userMap.put(user.getId(), user));

        List<BlockResponse> responses = new ArrayList<>();

        for (UserBlock block : blocks) {

            User blockedUser = userMap.get(block.getBlockedId());

            if (blockedUser == null) {
                continue;
            }

            responses.add(
                    toBlockResponse(block, blockedUser));
        }

        return responses;
    }

    // ==========================================
    // 4. GET BLOCK STATUS
    // ==========================================

    public BlockStatusResponse getBlockStatus(
            String currentUserEmail,
            String targetUserId) {
        User currentUser = getCurrentUser(currentUserEmail);

        validateTargetUser(
                currentUser.getId(),
                targetUserId);

        getUserById(targetUserId);

        boolean blockedByMe = isBlockedBy(
                currentUser.getId(),
                targetUserId);

        boolean canInteract = !isBlockedBetween(
                currentUser.getId(),
                targetUserId);

        return new BlockStatusResponse(
                targetUserId,
                blockedByMe,
                canInteract);
    }

    // ==========================================
    // 5. COUNT BLOCKED USERS
    // ==========================================

    public long countBlockedUsers(
            String currentUserEmail) {
        User currentUser = getCurrentUser(currentUserEmail);

        return blockRepository.countByBlockerId(
                currentUser.getId());
    }

    // ==========================================
    // 6. CHECK ONE-WAY BLOCK
    // ==========================================

    public boolean isBlockedBy(
            String blockerId,
            String blockedId) {
        if (isInvalidUserPair(blockerId, blockedId)) {
            return false;
        }

        return blockRepository
                .existsByBlockerIdAndBlockedId(
                        blockerId,
                        blockedId);
    }

    // ==========================================
    // 7. CHECK TWO-WAY BLOCK
    // ==========================================

    public boolean isBlockedBetween(
            String userId1,
            String userId2) {
        if (isInvalidUserPair(userId1, userId2)) {
            return false;
        }

        return blockRepository.existsBlockBetween(
                userId1,
                userId2);
    }

    // ==========================================
    // 8. VALIDATE INTERACTION
    // ==========================================

    public void validateInteraction(
            String userId1,
            String userId2) {
        if (isInvalidUserPair(userId1, userId2)) {
            throw new IllegalArgumentException(
                    "Invalid user IDs");
        }

        if (isBlockedBetween(userId1, userId2)) {
            throw new IllegalArgumentException(
                    "Interaction with this user is not allowed");
        }
    }

    // ==========================================
    // 9. GET BLOCKED USER IDS
    // ==========================================

    public Set<String> getBlockedUserIds(
            String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException(
                    "User ID cannot be empty");
        }

        List<UserBlock> blocks = blockRepository.findAllBlocksByUserId(
                userId);

        Set<String> blockedUserIds = new HashSet<>();

        for (UserBlock block : blocks) {

            if (userId.equals(block.getBlockerId())) {

                blockedUserIds.add(
                        block.getBlockedId());

            } else if (userId.equals(block.getBlockedId())) {

                blockedUserIds.add(
                        block.getBlockerId());
            }
        }

        return blockedUserIds;
    }

    // ==========================================
    // 10. REALTIME BLOCK EVENTS
    // ==========================================

    private void publishBlockEvents(
            String eventName,
            User currentUser,
            User targetUser,
            boolean blockedByMe) {
        Instant timestamp = Instant.now();

        boolean canInteract = !isBlockedBetween(
                currentUser.getId(),
                targetUser.getId());

        // Event dành cho người thực hiện block/unblock
        BlockEvent currentUserEvent = new BlockEvent(
                eventName,
                targetUser.getId(),
                blockedByMe,
                canInteract,
                timestamp);

        messagingTemplate.convertAndSendToUser(
                currentUser.getEmail(),
                "/queue/blocks",
                currentUserEvent);

        // Kiểm tra người còn lại có chặn ngược không
        boolean targetBlockedByMe = isBlockedBy(
                targetUser.getId(),
                currentUser.getId());

        // Event dành cho người còn lại
        BlockEvent targetUserEvent = new BlockEvent(
                "INTERACTION_STATUS_UPDATED",
                currentUser.getId(),
                targetBlockedByMe,
                canInteract,
                timestamp);

        messagingTemplate.convertAndSendToUser(
                targetUser.getEmail(),
                "/queue/blocks",
                targetUserEvent);
    }

    // ==========================================
    // PRIVATE HELPER METHODS
    // ==========================================

    private User getCurrentUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException(
                        "Current user not found"));
    }

    private User getUserById(String userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found"));
    }

    private void validateTargetUser(
            String currentUserId,
            String targetUserId) {
        if (targetUserId == null ||
                targetUserId.isBlank()) {

            throw new IllegalArgumentException(
                    "Target user ID cannot be empty");
        }

        if (currentUserId.equals(targetUserId)) {

            throw new IllegalArgumentException(
                    "Cannot perform this action on yourself");
        }
    }

    private boolean isInvalidUserPair(
            String userId1,
            String userId2) {
        return userId1 == null
                || userId2 == null
                || userId1.isBlank()
                || userId2.isBlank()
                || userId1.equals(userId2);
    }

    private BlockResponse toBlockResponse(
            UserBlock block,
            User blockedUser) {
        return new BlockResponse(
                block.getId(),
                blockedUser.getId(),
                blockedUser.getUsername(),
                blockedUser.getAvatar(),
                block.getCreatedAt());
    }
}
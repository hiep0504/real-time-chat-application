package com.chatapp.chatapp.friendship;

import com.chatapp.chatapp.friendship.dto.FriendResponse;
import com.chatapp.chatapp.friendship.dto.FriendshipEvent;
import com.chatapp.chatapp.friendship.dto.FriendshipResponse;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;
import com.chatapp.chatapp.presence.UserPresenceService;
import com.chatapp.chatapp.block.BlockRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

@Service
public class FriendshipService {

        private final FriendshipRepository friendshipRepository;
        private final UserRepository userRepository;
        private final MongoTemplate mongoTemplate;
        private final SimpMessagingTemplate messagingTemplate;
        private final UserPresenceService userPresenceService;
        private final BlockRepository blockRepository;

        public FriendshipService(
                        FriendshipRepository friendshipRepository,
                        UserRepository userRepository,
                        MongoTemplate mongoTemplate,
                        SimpMessagingTemplate messagingTemplate,
                        UserPresenceService userPresenceService,
                        BlockRepository blockRepository) {
                this.friendshipRepository = friendshipRepository;
                this.userRepository = userRepository;
                this.mongoTemplate = mongoTemplate;
                this.messagingTemplate = messagingTemplate;
                this.userPresenceService = userPresenceService;
                this.blockRepository = blockRepository;
        }

        // =====================================================
        // 1. GỬI LỜI MỜI KẾT BẠN
        // =====================================================

        public FriendshipResponse sendFriendRequest(
                        String currentUserEmail,
                        String receiverId) {

                User currentUser = getCurrentUser(currentUserEmail);

                if (receiverId == null || receiverId.isBlank()) {
                        throw new IllegalArgumentException(
                                        "Receiver ID cannot be empty");
                }

                receiverId = receiverId.trim();

                if (currentUser.getId().equals(receiverId)) {
                        throw new IllegalArgumentException(
                                        "Cannot send friend request to yourself");
                }

                User receiver = getUserById(receiverId);

                validateNotBlocked(
                                currentUser.getId(),
                                receiver.getId());

                String userPairKey = Friendship.generateUserPairKey(
                                currentUser.getId(),
                                receiver.getId());

                Friendship existingFriendship = friendshipRepository
                                .findByUserPairKey(userPairKey)
                                .orElse(null);

                Friendship savedFriendship;

                // Chưa tồn tại quan hệ
                if (existingFriendship == null) {

                        Friendship friendship = new Friendship(
                                        currentUser.getId(),
                                        receiver.getId());

                        try {
                                savedFriendship = friendshipRepository.insert(friendship);

                        } catch (DuplicateKeyException exception) {

                                throw new IllegalArgumentException(
                                                "Friendship already exists. Please try again");
                        }

                } else {

                        // Đã là bạn bè
                        if (existingFriendship.getStatus() == FriendshipStatus.ACCEPTED) {

                                throw new IllegalArgumentException(
                                                "You are already friends");
                        }

                        // Đang có lời mời chờ phản hồi
                        if (existingFriendship.getStatus() == FriendshipStatus.PENDING) {

                                if (currentUser.getId().equals(
                                                existingFriendship.getRequesterId())) {
                                        throw new IllegalArgumentException(
                                                        "Friend request already sent");
                                }

                                throw new IllegalArgumentException(
                                                "You already have an incoming friend request "
                                                                + "from this user");
                        }

                        // Gửi lại lời mời sau khi quan hệ đã kết thúc
                        Query query = new Query(
                                        Criteria.where("_id")
                                                        .is(existingFriendship.getId())
                                                        .and("status")
                                                        .in(
                                                                        FriendshipStatus.REJECTED,
                                                                        FriendshipStatus.CANCELLED,
                                                                        FriendshipStatus.UNFRIENDED)
                                                        .and("updatedAt")
                                                        .is(existingFriendship.getUpdatedAt()));

                        Instant now = Instant.now();

                        Update update = new Update()
                                        .set("requesterId", currentUser.getId())
                                        .set("receiverId", receiver.getId())
                                        .set("status", FriendshipStatus.PENDING)
                                        .set("createdAt", now)
                                        .set("updatedAt", now)
                                        .set("acceptedAt", null);

                        savedFriendship = updateFriendship(query, update);
                }

                // Gửi sự kiện realtime
                publishFriendshipEvent(
                                "FRIEND_REQUEST_SENT",
                                savedFriendship,
                                currentUser.getId(),
                                currentUser,
                                receiver);

                return toFriendshipResponse(
                                savedFriendship,
                                currentUser,
                                receiver);
        }

        // =====================================================
        // 2. CHẤP NHẬN LỜI MỜI KẾT BẠN
        // =====================================================

        public FriendshipResponse acceptFriendRequest(
                        String currentUserEmail,
                        String friendshipId) {

                return changePendingRequestStatus(
                                currentUserEmail,
                                friendshipId,
                                FriendshipStatus.ACCEPTED,
                                false,
                                "FRIEND_REQUEST_ACCEPTED");
        }

        // =====================================================
        // 3. TỪ CHỐI LỜI MỜI KẾT BẠN
        // =====================================================

        public FriendshipResponse rejectFriendRequest(
                        String currentUserEmail,
                        String friendshipId) {

                return changePendingRequestStatus(
                                currentUserEmail,
                                friendshipId,
                                FriendshipStatus.REJECTED,
                                false,
                                "FRIEND_REQUEST_REJECTED");
        }

        // =====================================================
        // 4. THU HỒI LỜI MỜI KẾT BẠN
        // =====================================================

        public FriendshipResponse cancelFriendRequest(
                        String currentUserEmail,
                        String friendshipId) {

                return changePendingRequestStatus(
                                currentUserEmail,
                                friendshipId,
                                FriendshipStatus.CANCELLED,
                                true,
                                "FRIEND_REQUEST_CANCELLED");
        }

        // =====================================================
        // 5. LẤY DANH SÁCH LỜI MỜI ĐÃ NHẬN
        // =====================================================

        public List<FriendshipResponse> getIncomingRequests(
                        String currentUserEmail) {

                User currentUser = getCurrentUser(currentUserEmail);

                List<Friendship> friendships = friendshipRepository
                                .findByReceiverIdAndStatusOrderByUpdatedAtDesc(
                                                currentUser.getId(),
                                                FriendshipStatus.PENDING);

                return toFriendshipResponseList(friendships);
        }

        // =====================================================
        // 6. LẤY DANH SÁCH LỜI MỜI ĐÃ GỬI
        // =====================================================

        public List<FriendshipResponse> getOutgoingRequests(
                        String currentUserEmail) {

                User currentUser = getCurrentUser(currentUserEmail);

                List<Friendship> friendships = friendshipRepository
                                .findByRequesterIdAndStatusOrderByUpdatedAtDesc(
                                                currentUser.getId(),
                                                FriendshipStatus.PENDING);

                return toFriendshipResponseList(friendships);
        }

        // =====================================================
        // 7. LẤY DANH SÁCH BẠN BÈ
        // =====================================================

        public List<FriendResponse> getFriends(
                        String currentUserEmail) {

                User currentUser = getCurrentUser(currentUserEmail);

                List<Friendship> friendships = friendshipRepository.findFriendsByUserId(
                                currentUser.getId());

                Set<String> friendIds = new HashSet<>();

                for (Friendship friendship : friendships) {

                        String friendId = getOtherUserId(
                                        friendship,
                                        currentUser.getId());

                        friendIds.add(friendId);
                }

                // Lấy thông tin bạn bè trong một lần truy vấn
                Map<String, User> userMap = new HashMap<>();

                userRepository.findAllById(friendIds)
                                .forEach(user -> userMap.put(user.getId(), user));

                List<FriendResponse> responses = new ArrayList<>();

                for (Friendship friendship : friendships) {

                        String friendId = getOtherUserId(
                                        friendship,
                                        currentUser.getId());

                        User friend = userMap.get(friendId);

                        if (friend == null) {
                                continue;
                        }

                        // responses.add(
                        // new FriendResponse(
                        // friendship.getId(),
                        // friend.getId(),
                        // friend.getUsername(),
                        // friend.getAvatar(),

                        // // Tạm thời, tích hợp Presence ở bước sau
                        // false,
                        // null,

                        // friendship.getAcceptedAt()));
                        responses.add(
                                        new FriendResponse(
                                                        friendship.getId(),
                                                        friend.getId(),
                                                        friend.getUsername(),
                                                        friend.getAvatar(),
                                                        userPresenceService.isOnline(friend.getId()),
                                                        friend.getLastSeen(),
                                                        friendship.getAcceptedAt()));
                }

                return responses;
        }

        // =====================================================
        // 8. HỦY KẾT BẠN
        // =====================================================

        public FriendshipResponse unfriend(
                        String currentUserEmail,
                        String friendId) {

                User currentUser = getCurrentUser(currentUserEmail);

                if (friendId == null || friendId.isBlank()) {
                        throw new IllegalArgumentException(
                                        "Friend ID cannot be empty");
                }

                friendId = friendId.trim();

                String userPairKey = Friendship.generateUserPairKey(
                                currentUser.getId(),
                                friendId);

                Friendship friendship = friendshipRepository
                                .findByUserPairKey(userPairKey)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Friendship not found"));

                if (friendship.getStatus() != FriendshipStatus.ACCEPTED) {

                        throw new IllegalArgumentException(
                                        "You are not friends with this user");
                }

                User requester = getUserById(
                                friendship.getRequesterId());

                User receiver = getUserById(
                                friendship.getReceiverId());

                Query query = new Query(
                                Criteria.where("_id")
                                                .is(friendship.getId())
                                                .and("userPairKey")
                                                .is(userPairKey)
                                                .and("status")
                                                .is(FriendshipStatus.ACCEPTED)
                                                .and("acceptedAt")
                                                .is(friendship.getAcceptedAt()));

                Update update = new Update()
                                .set("status", FriendshipStatus.UNFRIENDED)
                                .set("updatedAt", Instant.now())
                                .set("acceptedAt", null);

                Friendship updatedFriendship = updateFriendship(query, update);

                publishFriendshipEvent(
                                "FRIEND_REMOVED",
                                updatedFriendship,
                                currentUser.getId(),
                                requester,
                                receiver);

                return toFriendshipResponse(
                                updatedFriendship,
                                requester,
                                receiver);
        }

        // =====================================================
        // 9. KIỂM TRA TRẠNG THÁI QUAN HỆ
        // =====================================================

        public Map<String, Object> getFriendshipStatus(
                        String currentUserEmail,
                        String targetUserId) {
                User currentUser = getCurrentUser(currentUserEmail);

                if (targetUserId == null || targetUserId.isBlank()) {
                        throw new IllegalArgumentException(
                                        "Target user ID cannot be empty");
                }

                targetUserId = targetUserId.trim();

                getUserById(targetUserId);

                Map<String, Object> response = new HashMap<>();

                response.put("userId", targetUserId);

                // 1. Đang xem chính mình
                if (currentUser.getId().equals(targetUserId)) {

                        response.put("status", "SELF");
                        response.put("friendshipId", null);
                        response.put("isFriend", false);
                        response.put("canSendRequest", false);

                        return response;
                }

                // 2. Kiểm tra Block theo cả hai chiều
                if (blockRepository.existsBlockBetween(
                                currentUser.getId(),
                                targetUserId)) {
                        response.put("status", "NONE");
                        response.put("friendshipId", null);
                        response.put("isFriend", false);
                        response.put("canSendRequest", false);

                        return response;
                }

                // 3. Tìm quan hệ Friendship
                String userPairKey = Friendship.generateUserPairKey(
                                currentUser.getId(),
                                targetUserId);

                Friendship friendship = friendshipRepository
                                .findByUserPairKey(userPairKey)
                                .orElse(null);

                // 4. Chưa có quan hệ
                if (friendship == null) {

                        response.put("status", "NONE");
                        response.put("friendshipId", null);
                        response.put("isFriend", false);
                        response.put("canSendRequest", true);

                        return response;
                }

                // 5. Xác định trạng thái Friendship
                String status;

                switch (friendship.getStatus()) {

                        case PENDING:

                                if (currentUser.getId().equals(
                                                friendship.getRequesterId())) {
                                        status = "REQUEST_SENT";
                                } else {
                                        status = "REQUEST_RECEIVED";
                                }

                                break;

                        case ACCEPTED:
                                status = "FRIENDS";
                                break;

                        default:
                                status = "NONE";
                                break;
                }

                response.put("friendshipId", friendship.getId());
                response.put("status", status);

                response.put(
                                "isFriend",
                                friendship.getStatus() == FriendshipStatus.ACCEPTED);

                response.put(
                                "canSendRequest",
                                friendship.getStatus() != FriendshipStatus.ACCEPTED
                                                && friendship.getStatus() != FriendshipStatus.PENDING);

                return response;
        }

        // =====================================================
        // 10. ĐẾM SỐ LƯỢNG BẠN BÈ
        // =====================================================

        public long countFriends(String currentUserEmail) {

                User currentUser = getCurrentUser(currentUserEmail);

                return friendshipRepository.countFriendsByUserId(
                                currentUser.getId());
        }

        // =====================================================
        // 11. KIỂM TRA HAI NGƯỜI CÓ PHẢI BẠN BÈ KHÔNG
        // =====================================================

        public boolean areFriends(
                        String userId1,
                        String userId2) {

                if (userId1 == null || userId2 == null
                                || userId1.isBlank() || userId2.isBlank()
                                || userId1.equals(userId2)) {

                        return false;
                }

                String userPairKey = Friendship.generateUserPairKey(
                                userId1,
                                userId2);

                return friendshipRepository
                                .findByUserPairKey(userPairKey)
                                .map(friendship -> friendship.getStatus() == FriendshipStatus.ACCEPTED)
                                .orElse(false);
        }

        // =====================================================
        // PRIVATE METHODS
        // =====================================================

        // Xử lý chung Accept, Reject và Cancel
        private FriendshipResponse changePendingRequestStatus(
                        String currentUserEmail,
                        String friendshipId,
                        FriendshipStatus newStatus,
                        boolean requesterAction,
                        String eventName) {

                User currentUser = getCurrentUser(currentUserEmail);

                if (friendshipId == null || friendshipId.isBlank()) {
                        throw new IllegalArgumentException(
                                        "Friendship ID cannot be empty");
                }

                Friendship friendship = friendshipRepository
                                .findById(friendshipId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Friend request not found"));

                // Cancel: chỉ requester
                // Accept và Reject: chỉ receiver
                String allowedUserId = requesterAction
                                ? friendship.getRequesterId()
                                : friendship.getReceiverId();

                if (!currentUser.getId().equals(allowedUserId)) {

                        throw new IllegalArgumentException(
                                        "You do not have permission to perform this action");
                }

                if (friendship.getStatus() != FriendshipStatus.PENDING) {

                        throw new IllegalArgumentException(
                                        "Friend request is no longer pending");
                }

                User requester = getUserById(
                                friendship.getRequesterId());

                User receiver = getUserById(
                                friendship.getReceiverId());

                if (newStatus == FriendshipStatus.ACCEPTED) {
                        validateNotBlocked(
                                        requester.getId(),
                                        receiver.getId());
                }

                Query query = new Query(
                                Criteria.where("_id")
                                                .is(friendship.getId())
                                                .and("requesterId")
                                                .is(friendship.getRequesterId())
                                                .and("receiverId")
                                                .is(friendship.getReceiverId())
                                                .and("status")
                                                .is(FriendshipStatus.PENDING)
                                                .and("createdAt")
                                                .is(friendship.getCreatedAt()));

                Instant now = Instant.now();

                Update update = new Update()
                                .set("status", newStatus)
                                .set("updatedAt", now)
                                .set(
                                                "acceptedAt",
                                                newStatus == FriendshipStatus.ACCEPTED
                                                                ? now
                                                                : null);

                Friendship updatedFriendship = updateFriendship(query, update);

                publishFriendshipEvent(
                                eventName,
                                updatedFriendship,
                                currentUser.getId(),
                                requester,
                                receiver);

                return toFriendshipResponse(
                                updatedFriendship,
                                requester,
                                receiver);
        }

        // Atomic update
        private Friendship updateFriendship(
                        Query query,
                        Update update) {

                Friendship friendship = mongoTemplate.findAndModify(
                                query,
                                update,
                                FindAndModifyOptions.options()
                                                .returnNew(true),
                                Friendship.class);

                if (friendship == null) {
                        throw new IllegalArgumentException(
                                        "Friendship status has changed. Please try again");
                }

                return friendship;
        }

        // Lấy người dùng đang đăng nhập
        private User getCurrentUser(String currentUserEmail) {

                return userRepository.findByEmail(currentUserEmail)
                                .orElseThrow(() -> new IllegalStateException(
                                                "Current user not found"));
        }

        // Lấy user theo ID
        private User getUserById(String userId) {

                return userRepository.findById(userId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "User not found"));
        }

        // Lấy ID người còn lại trong quan hệ
        private String getOtherUserId(
                        Friendship friendship,
                        String currentUserId) {

                if (currentUserId.equals(
                                friendship.getRequesterId())) {
                        return friendship.getReceiverId();
                }

                if (currentUserId.equals(
                                friendship.getReceiverId())) {
                        return friendship.getRequesterId();
                }

                throw new IllegalArgumentException(
                                "User is not part of this friendship");
        }

        // Chuyển Entity sang DTO
        private FriendshipResponse toFriendshipResponse(
                        Friendship friendship,
                        User requester,
                        User receiver) {

                return new FriendshipResponse(
                                friendship.getId(),

                                friendship.getRequesterId(),
                                requester.getUsername(),
                                requester.getAvatar(),

                                friendship.getReceiverId(),
                                receiver.getUsername(),
                                receiver.getAvatar(),

                                friendship.getStatus(),

                                friendship.getCreatedAt(),
                                friendship.getUpdatedAt(),
                                friendship.getAcceptedAt());
        }

        // Chuyển danh sách Entity sang danh sách DTO
        private List<FriendshipResponse> toFriendshipResponseList(
                        List<Friendship> friendships) {

                Set<String> userIds = new HashSet<>();

                for (Friendship friendship : friendships) {

                        userIds.add(friendship.getRequesterId());
                        userIds.add(friendship.getReceiverId());
                }

                Map<String, User> userMap = new HashMap<>();

                userRepository.findAllById(userIds)
                                .forEach(user -> userMap.put(user.getId(), user));

                List<FriendshipResponse> responses = new ArrayList<>();

                for (Friendship friendship : friendships) {

                        User requester = userMap.get(
                                        friendship.getRequesterId());

                        User receiver = userMap.get(
                                        friendship.getReceiverId());

                        if (requester == null || receiver == null) {
                                continue;
                        }

                        responses.add(
                                        toFriendshipResponse(
                                                        friendship,
                                                        requester,
                                                        receiver));
                }

                return responses;
        }

        // Gửi sự kiện realtime đến cả hai người dùng
        private void publishFriendshipEvent(
                        String eventName,
                        Friendship friendship,
                        String actorId,
                        User requester,
                        User receiver) {

                FriendshipEvent event = new FriendshipEvent(
                                eventName,
                                friendship.getId(),
                                friendship.getRequesterId(),
                                friendship.getReceiverId(),
                                actorId,
                                friendship.getStatus(),
                                Instant.now());

                messagingTemplate.convertAndSendToUser(
                                requester.getEmail(),
                                "/queue/friendships",
                                event);

                messagingTemplate.convertAndSendToUser(
                                receiver.getEmail(),
                                "/queue/friendships",
                                event);
        }

        private void validateNotBlocked(
                        String userId1,
                        String userId2) {
                if (blockRepository.existsBlockBetween(
                                userId1,
                                userId2)) {
                        throw new IllegalArgumentException(
                                        "Interaction with this user is not allowed");
                }
        }

        // ==========================================
        // REMOVE FRIENDSHIP WHEN BLOCKING
        // ==========================================

        public void removeFriendshipOnBlock(
                        String blockerId,
                        String blockedId) {
                String userPairKey = Friendship.generateUserPairKey(
                                blockerId,
                                blockedId);

                Query query = new Query(
                                Criteria.where("userPairKey")
                                                .is(userPairKey)
                                                .and("status")
                                                .in(
                                                                FriendshipStatus.ACCEPTED,
                                                                FriendshipStatus.PENDING));

                Instant now = Instant.now();

                // Nếu đang là bạn bè thì chuyển UNFRIENDED
                Query acceptedQuery = new Query(
                                Criteria.where("userPairKey")
                                                .is(userPairKey)
                                                .and("status")
                                                .is(FriendshipStatus.ACCEPTED));

                Update acceptedUpdate = new Update()
                                .set("status", FriendshipStatus.UNFRIENDED)
                                .set("updatedAt", now)
                                .set("acceptedAt", null);

                mongoTemplate.updateFirst(
                                acceptedQuery,
                                acceptedUpdate,
                                Friendship.class);

                // Nếu đang có lời mời thì chuyển CANCELLED
                Query pendingQuery = new Query(
                                Criteria.where("userPairKey")
                                                .is(userPairKey)
                                                .and("status")
                                                .is(FriendshipStatus.PENDING));

                Update pendingUpdate = new Update()
                                .set("status", FriendshipStatus.CANCELLED)
                                .set("updatedAt", now)
                                .set("acceptedAt", null);

                mongoTemplate.updateFirst(
                                pendingQuery,
                                pendingUpdate,
                                Friendship.class);
        }
}
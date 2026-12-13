
package com.chatapp.chatapp.search.service;

import com.chatapp.chatapp.block.BlockService;
import com.chatapp.chatapp.common.util.SearchUtils;
import com.chatapp.chatapp.friendship.Friendship;
import com.chatapp.chatapp.friendship.FriendshipRepository;
import com.chatapp.chatapp.friendship.FriendshipStatus;
import com.chatapp.chatapp.search.dto.SearchRequest;
import com.chatapp.chatapp.search.dto.SearchResponse;
import com.chatapp.chatapp.search.dto.UserSearchResponse;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.HashSet;

@Service
public class UserSearchService {

    private final UserRepository userRepository;
    private final FriendshipRepository friendshipRepository;
    private final BlockService blockService;

    public UserSearchService(
            UserRepository userRepository,
            FriendshipRepository friendshipRepository,
            BlockService blockService
    ) {
        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
        this.blockService = blockService;
    }

    // =====================================================
    // SEARCH USERS
    // =====================================================

    public SearchResponse<UserSearchResponse> searchUsers(
            String currentUserId,
            SearchRequest request
    ) {

        String keyword = request.keyword();

        // Tìm kiếm username chứa từ khóa
        String usernamePattern =
                SearchUtils.containsPattern(keyword);

        // Tìm kiếm email chính xác
        String emailPattern =
                SearchUtils.exactPattern(keyword);

        // Tạo phân trang và sắp xếp
        Pageable pageable = SearchUtils.createPageable(
                request.page(),
                request.size(),
                Sort.by(
                        Sort.Order.asc("username"),
                        Sort.Order.asc("id")
                )
        );

        // =================================================
        // BLOCK FILTER
        // =================================================

        // Lấy danh sách user có quan hệ block hai chiều
        Set<String> excludedUserIds = new HashSet<>(
                blockService.getBlockedUserIds(currentUserId)
        );

        // Loại bỏ chính mình khỏi kết quả tìm kiếm
        excludedUserIds.add(currentUserId);

        // Tìm kiếm và loại bỏ các user không được phép
        // xuất hiện trước khi phân trang
        Page<User> users = userRepository.searchUsers(
                List.copyOf(excludedUserIds),
                usernamePattern,
                emailPattern,
                keyword,
                pageable
        );

        // Tạo danh sách userPairKey
        List<String> userPairKeys = users.getContent()
                .stream()
                .map(user ->
                        Friendship.generateUserPairKey(
                                currentUserId,
                                user.getId()
                        )
                )
                .toList();

        // Lấy thông tin quan hệ kết bạn trong một truy vấn
        Map<String, Friendship> friendshipMap =
                new HashMap<>();

        if (!userPairKeys.isEmpty()) {

            friendshipRepository
                    .findByUserPairKeyIn(userPairKeys)
                    .forEach(friendship ->
                            friendshipMap.put(
                                    friendship.getUserPairKey(),
                                    friendship
                            )
                    );
        }

        // Chuyển User Entity sang UserSearchResponse
        Page<UserSearchResponse> result = users.map(user -> {

            String userPairKey =
                    Friendship.generateUserPairKey(
                            currentUserId,
                            user.getId()
                    );

            Friendship friendship =
                    friendshipMap.get(userPairKey);

            return toUserSearchResponse(
                    currentUserId,
                    user,
                    friendship
            );
        });

        // Trả về response phân trang dùng chung
        return SearchResponse.from(keyword, result);
    }

    // =====================================================
    // PRIVATE METHODS
    // =====================================================

    private UserSearchResponse toUserSearchResponse(
            String currentUserId,
            User user,
            Friendship friendship
    ) {

        String friendshipId = null;
        String friendshipStatus = "NONE";

        boolean isFriend = false;
        boolean canSendRequest = true;

        if (friendship != null) {

            friendshipId = friendship.getId();

            // Đã là bạn bè
            if (friendship.getStatus()
                    == FriendshipStatus.ACCEPTED) {

                friendshipStatus = "FRIENDS";
                isFriend = true;
                canSendRequest = false;

            // Đang có lời mời kết bạn
            } else if (friendship.getStatus()
                    == FriendshipStatus.PENDING) {

                canSendRequest = false;

                // Người dùng hiện tại là người gửi
                if (currentUserId.equals(
                        friendship.getRequesterId()
                )) {

                    friendshipStatus = "REQUEST_SENT";

                // Người dùng hiện tại là người nhận
                } else {

                    friendshipStatus = "REQUEST_RECEIVED";
                }
            }
        }

        return new UserSearchResponse(
                user.getId(),
                user.getUsername(),
                user.getAvatar(),
                friendshipId,
                friendshipStatus,
                isFriend,
                canSendRequest
        );
    }
}

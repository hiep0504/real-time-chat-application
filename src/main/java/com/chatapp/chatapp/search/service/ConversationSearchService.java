package com.chatapp.chatapp.search.service;

import com.chatapp.chatapp.common.util.SearchUtils;
import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.search.dto.ConversationSearchResponse;
import com.chatapp.chatapp.search.dto.SearchRequest;
import com.chatapp.chatapp.search.dto.SearchResponse;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

@Service
public class ConversationSearchService {

    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public ConversationSearchService(
            ConversationRepository conversationRepository,
            UserRepository userRepository
    ) {
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    public SearchResponse<ConversationSearchResponse>
            searchConversations(
                    String currentUserId,
                    SearchRequest request
            ) {

        String keywordPattern =
                SearchUtils.containsPattern(
                        request.keyword()
                );

        Pageable pageable = SearchUtils.createPageable(
                request.page(),
                request.size(),
                Sort.by(
                        Sort.Order.desc("updatedAt"),
                        Sort.Order.desc("id")
                )
        );

        // Tìm các user có username khớp từ khóa
        List<User> matchedUsers =
                userRepository
                        .findUsersForConversationSearch(
                                currentUserId,
                                keywordPattern
                        );

        List<String> matchedUserIds = matchedUsers
                .stream()
                .map(User::getId)
                .toList();

        // Tìm kiếm cuộc trò chuyện
        Page<Conversation> conversations =
                conversationRepository.searchConversations(
                        currentUserId,
                        keywordPattern,
                        matchedUserIds,
                        pageable
                );

        // Cache thông tin user đã tìm được
        Map<String, User> userMap = new HashMap<>();

        for (User user : matchedUsers) {

            userMap.put(
                    user.getId(),
                    user
            );
        }

        // Bổ sung những user còn thiếu
        Set<String> missingUserIds = new HashSet<>();

        for (Conversation conversation
                : conversations.getContent()) {

            if ("PRIVATE".equals(
                    String.valueOf(conversation.getType())
            )) {

                for (String memberId
                        : conversation.getMemberIds()) {

                    if (!memberId.equals(currentUserId)
                            && !userMap.containsKey(memberId)) {

                        missingUserIds.add(memberId);
                    }
                }
            }
        }

        if (!missingUserIds.isEmpty()) {

            userRepository.findAllById(missingUserIds)
                    .forEach(user ->
                            userMap.put(user.getId(), user)
                    );
        }

        Page<ConversationSearchResponse> result =
                conversations.map(conversation ->
                        toResponse(
                                conversation,
                                currentUserId,
                                userMap
                        )
                );

        return SearchResponse.from(
                request.keyword(),
                result
        );
    }

    private ConversationSearchResponse toResponse(
            Conversation conversation,
            String currentUserId,
            Map<String, User> userMap
    ) {

        String type = String.valueOf(
                conversation.getType()
        );

        String name = conversation.getName();
        String avatar = conversation.getAvatar();
        String otherUserId = null;

        // Xử lý cuộc trò chuyện cá nhân
        if ("PRIVATE".equals(type)) {

            otherUserId = conversation
                    .getMemberIds()
                    .stream()
                    .filter(id -> !id.equals(currentUserId))
                    .findFirst()
                    .orElse(null);

            User otherUser = userMap.get(otherUserId);

            if (otherUser != null) {

                name = otherUser.getUsername();
                avatar = otherUser.getAvatar();

            } else {

                name = "Unknown user";
                avatar = null;
            }
        }

        return new ConversationSearchResponse(
                conversation.getId(),
                type,
                name,
                avatar,
                otherUserId,
                conversation.getMemberIds().size(),
                conversation.getUpdatedAt()
        );
    }
}
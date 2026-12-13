package com.chatapp.chatapp.search.service;

import com.chatapp.chatapp.common.util.SearchUtils;
import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.message.Message;
import com.chatapp.chatapp.message.MessageRepository;
import com.chatapp.chatapp.search.dto.MessageSearchResponse;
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
public class MessageSearchService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public MessageSearchService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            UserRepository userRepository
    ) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    public SearchResponse<MessageSearchResponse> searchMessages(
            String currentUserId,
            SearchRequest request,
            String conversationId
    ) {

        // Tạo Pageable
        Pageable pageable = SearchUtils.createPageable(
                request.page(),
                request.size(),
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        // Lấy tất cả cuộc trò chuyện có quyền truy cập
        List<Conversation> conversations =
                conversationRepository
                        .findSearchableConversations(
                                currentUserId
                        );

        // Tìm kiếm trong một cuộc trò chuyện cụ thể
        if (conversationId != null) {

            if (conversationId.isBlank()) {
                throw new IllegalArgumentException(
                        "Conversation ID cannot be empty"
                );
            }

            String targetId = conversationId.trim();

            conversations = conversations.stream()
                    .filter(conversation ->
                            conversation.getId().equals(targetId)
                    )
                    .toList();

            if (conversations.isEmpty()) {
                throw new IllegalArgumentException(
                        "Conversation not found or access denied"
                );
            }
        }

        // Không có cuộc trò chuyện nào
        if (conversations.isEmpty()) {

            return SearchResponse.from(
                    request.keyword(),
                    Page.<MessageSearchResponse>empty(pageable)
            );
        }

        Map<String, Conversation> conversationMap =
                new HashMap<>();

        for (Conversation conversation : conversations) {

            conversationMap.put(
                    conversation.getId(),
                    conversation
            );
        }

        List<String> conversationIds =
                List.copyOf(conversationMap.keySet());

        // Tìm kiếm tin nhắn
        Page<Message> messages =
                messageRepository.searchMessages(
                        conversationIds,
                        SearchUtils.containsPattern(
                                request.keyword()
                        ),
                        pageable
                );

        // Lấy danh sách senderId
        Set<String> userIds = new HashSet<>();

        for (Message message : messages.getContent()) {

            userIds.add(message.getSenderId());

            Conversation conversation = conversationMap.get(
                    message.getConversationId()
            );

            if (conversation != null
                    && "PRIVATE".equals(
                            String.valueOf(conversation.getType())
                    )) {

                conversation.getMemberIds()
                        .stream()
                        .filter(id -> !id.equals(currentUserId))
                        .forEach(userIds::add);
            }
        }

        // Batch query: tránh N+1
        Map<String, User> userMap = new HashMap<>();

        userRepository.findAllById(userIds)
                .forEach(user ->
                        userMap.put(user.getId(), user)
                );

        // Chuyển Message sang DTO
        Page<MessageSearchResponse> result =
                messages.map(message -> {

                    User sender = userMap.get(
                            message.getSenderId()
                    );

                    Conversation conversation =
                            conversationMap.get(
                                    message.getConversationId()
                            );

                    String conversationName =
                            getConversationName(
                                    conversation,
                                    currentUserId,
                                    userMap
                            );

                    return new MessageSearchResponse(
                            message.getId(),
                            message.getConversationId(),
                            conversationName,
                            message.getSenderId(),

                            sender != null
                                    ? sender.getUsername()
                                    : "Unknown user",

                            sender != null
                                    ? sender.getAvatar()
                                    : null,

                            String.valueOf(message.getType()),
                            message.getContent(),
                            message.getCreatedAt()
                    );
                });

        return SearchResponse.from(
                request.keyword(),
                result
        );
    }

    private String getConversationName(
            Conversation conversation,
            String currentUserId,
            Map<String, User> userMap
    ) {

        if (conversation == null) {
            return null;
        }

        if ("GROUP".equals(
                String.valueOf(conversation.getType())
        )) {
            return conversation.getName();
        }

        return conversation.getMemberIds()
                .stream()
                .filter(id -> !id.equals(currentUserId))
                .map(userMap::get)
                .filter(user -> user != null)
                .map(User::getUsername)
                .findFirst()
                .orElse("Unknown user");
    }
}
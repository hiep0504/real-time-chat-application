package com.chatapp.chatapp.search;

import com.chatapp.chatapp.search.dto.*;
import com.chatapp.chatapp.search.service.UserSearchService;
import com.chatapp.chatapp.search.service.MessageSearchService;
import com.chatapp.chatapp.search.service.ConversationSearchService;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.stereotype.Service;

@Service
public class SearchService {

    private final UserRepository userRepository;
    private final UserSearchService userSearchService;
    private final MessageSearchService messageSearchService;
    private final ConversationSearchService conversationSearchService;

    public SearchService(
            UserRepository userRepository,
            UserSearchService userSearchService,
            MessageSearchService messageSearchService,
            ConversationSearchService conversationSearchService
    ) {
        this.userRepository = userRepository;
        this.userSearchService = userSearchService;
        this.messageSearchService = messageSearchService;
        this.conversationSearchService = conversationSearchService;
    }

    // =====================================================
    // 1. USER SEARCH
    // =====================================================

    public SearchResponse<UserSearchResponse> searchUsers(
            String currentUserEmail,
            SearchRequest request
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        return userSearchService.searchUsers(
                currentUser.getId(),
                request
        );
    }

    // =====================================================
    // 2. MESSAGE SEARCH
    // =====================================================

    public SearchResponse<MessageSearchResponse> searchMessages(
            String currentUserEmail,
            SearchRequest request,
            String conversationId
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        return messageSearchService.searchMessages(
                currentUser.getId(),
                request,
                conversationId
        );
    }

    // =====================================================
    // 3. CONVERSATION SEARCH
    // =====================================================

    public SearchResponse<ConversationSearchResponse> searchConversations(
            String currentUserEmail,
            SearchRequest request
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        return conversationSearchService.searchConversations(
                currentUser.getId(),
                request
        );
    }

    // =====================================================
    // 4. GLOBAL SEARCH
    // =====================================================

    public GlobalSearchResponse searchAll(
            String currentUserEmail,
            SearchRequest request
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        String currentUserId = currentUser.getId();

        SearchResponse<UserSearchResponse> users =
                userSearchService.searchUsers(
                        currentUserId,
                        request
                );

        SearchResponse<MessageSearchResponse> messages =
                messageSearchService.searchMessages(
                        currentUserId,
                        request,
                        null
                );

        SearchResponse<ConversationSearchResponse> conversations =
                conversationSearchService.searchConversations(
                        currentUserId,
                        request
                );

        return new GlobalSearchResponse(
                request.keyword(),
                users,
                messages,
                conversations
        );
    }

    // =====================================================
    // PRIVATE METHODS
    // =====================================================

    private User getCurrentUser(String currentUserEmail) {

        return userRepository.findByEmail(currentUserEmail)
                .orElseThrow(() -> new IllegalStateException(
                        "Current user not found"
                ));
    }
}
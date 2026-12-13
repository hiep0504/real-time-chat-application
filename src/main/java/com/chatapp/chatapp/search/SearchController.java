package com.chatapp.chatapp.search;

import com.chatapp.chatapp.search.dto.*;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final SearchService searchService;

    public SearchController(
            SearchService searchService
    ) {
        this.searchService = searchService;
    }

    // =====================================================
    // 1. USER SEARCH
    // =====================================================

    @GetMapping("/users")
    public ResponseEntity<SearchResponse<UserSearchResponse>>
            searchUsers(

            Authentication authentication,

            @RequestParam("keyword")
            String keyword,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        SearchRequest request =
                new SearchRequest(keyword, page, size);

        return ResponseEntity.ok(
                searchService.searchUsers(
                        authentication.getName(),
                        request
                )
        );
    }

    // =====================================================
    // 2. MESSAGE SEARCH
    // =====================================================

    @GetMapping("/messages")
    public ResponseEntity<SearchResponse<MessageSearchResponse>>
            searchMessages(

            Authentication authentication,

            @RequestParam("keyword")
            String keyword,

            @RequestParam(required = false)
            String conversationId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        SearchRequest request =
                new SearchRequest(keyword, page, size);

        return ResponseEntity.ok(
                searchService.searchMessages(
                        authentication.getName(),
                        request,
                        conversationId
                )
        );
    }

    // =====================================================
    // 3. CONVERSATION SEARCH
    // =====================================================

    @GetMapping("/conversations")
    public ResponseEntity<
            SearchResponse<ConversationSearchResponse>>
            searchConversations(

            Authentication authentication,

            @RequestParam("keyword")
            String keyword,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        SearchRequest request =
                new SearchRequest(keyword, page, size);

        return ResponseEntity.ok(
                searchService.searchConversations(
                        authentication.getName(),
                        request
                )
        );
    }

    // =====================================================
    // 4. GLOBAL SEARCH
    // =====================================================

    @GetMapping("/all")
    public ResponseEntity<GlobalSearchResponse> searchAll(

            Authentication authentication,

            @RequestParam("keyword")
            String keyword,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "5")
            int size
    ) {

        SearchRequest request =
                new SearchRequest(keyword, page, size);

        return ResponseEntity.ok(
                searchService.searchAll(
                        authentication.getName(),
                        request
                )
        );
    }
}
package com.chatapp.chatapp.search.dto;

import com.chatapp.chatapp.common.util.SearchUtils;

public record SearchRequest(
        String keyword,
        int page,
        int size
) {

    public SearchRequest {

        keyword = SearchUtils.normalizeKeyword(keyword);

        SearchUtils.validatePagination(page, size);
    }
}
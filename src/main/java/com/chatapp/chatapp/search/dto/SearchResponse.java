package com.chatapp.chatapp.search.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record SearchResponse<T>(
        String keyword,
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext,
        boolean hasPrevious
) {

    public static <T> SearchResponse<T> from(
            String keyword,
            Page<T> result
    ) {

        return new SearchResponse<>(
                keyword,
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext(),
                result.hasPrevious()
        );
    }
}
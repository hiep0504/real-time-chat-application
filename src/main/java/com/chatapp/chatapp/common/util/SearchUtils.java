package com.chatapp.chatapp.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.regex.Pattern;

public final class SearchUtils {

    public static final int MIN_KEYWORD_LENGTH = 2;
    public static final int MAX_KEYWORD_LENGTH = 100;
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private SearchUtils() {
    }

    // Chuẩn hóa và kiểm tra từ khóa
    public static String normalizeKeyword(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException(
                    "Search keyword cannot be empty"
            );
        }

        String normalized = keyword.trim();

        if (normalized.length() < MIN_KEYWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Search keyword must contain at least "
                            + MIN_KEYWORD_LENGTH + " characters"
            );
        }

        if (normalized.length() > MAX_KEYWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Search keyword must not exceed "
                            + MAX_KEYWORD_LENGTH + " characters"
            );
        }

        return normalized;
    }

    // Tìm kiếm gần đúng
    public static String containsPattern(String keyword) {
        return Pattern.quote(keyword);
    }

    // Tìm kiếm chính xác
    public static String exactPattern(String keyword) {
        return "^" + Pattern.quote(keyword) + "$";
    }

    // Tìm kiếm theo phần đầu của chuỗi
    public static String startsWithPattern(String keyword) {
        return "^" + Pattern.quote(keyword);
    }

    // Kiểm tra tham số phân trang
    public static void validatePagination(
            int page,
            int size
    ) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page must be greater than or equal to 0"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Size must be between 1 and "
                            + MAX_PAGE_SIZE
            );
        }
    }

    // Tạo Pageable dùng chung
    public static Pageable createPageable(
            int page,
            int size,
            Sort sort
    ) {

        validatePagination(page, size);

        return PageRequest.of(page, size, sort);
    }
}
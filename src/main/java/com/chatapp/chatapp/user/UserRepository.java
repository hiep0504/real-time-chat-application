
package com.chatapp.chatapp.user;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;

import java.util.Optional;
import java.util.List;

public interface UserRepository extends MongoRepository<User, String> {

    // Tìm user bằng email
    Optional<User> findByEmail(String email);

    // Kiểm tra email đã tồn tại
    boolean existsByEmail(String email);

    // Kiểm tra username đã tồn tại
    boolean existsByUsername(String username);

    // =====================================================
    // 1. USER SEARCH
    // =====================================================

    @Query(
        value = "{ '_id': { '$nin': ?0 }, " +
                "'$or': [ " +
                "{ 'username': { '$regex': ?1, '$options': 'i' } }, " +
                "{ 'email': { '$regex': ?2, '$options': 'i' } }, " +
                "{ 'phoneNumber': ?3 } " +
                "] }"
    )
    Page<User> searchUsers(
            List<String> excludedUserIds,
            String usernamePattern,
            String emailPattern,
            String phoneNumber,
            Pageable pageable
    );

    // =====================================================
    // 2. CONVERSATION SEARCH
    // =====================================================

    @Query(
        value = "{ " +
                "'_id': { '$ne': ?0 }, " +
                "'username': { '$regex': ?1, '$options': 'i' } " +
                "}"
    )
    List<User> findUsersForConversationSearch(
            String currentUserId,
            String keywordPattern
    );
}

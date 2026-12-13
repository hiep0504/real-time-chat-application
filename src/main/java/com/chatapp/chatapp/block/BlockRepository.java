package com.chatapp.chatapp.block;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BlockRepository
        extends MongoRepository<UserBlock, String> {

    // Kiểm tra A đã chặn B hay chưa
    boolean existsByBlockerIdAndBlockedId(
            String blockerId,
            String blockedId
    );

    // Tìm quan hệ chặn giữa A và B theo một chiều
    Optional<UserBlock> findByBlockerIdAndBlockedId(
            String blockerId,
            String blockedId
    );

    // Lấy danh sách người mà user đã chặn
    List<UserBlock> findByBlockerIdOrderByCreatedAtDesc(
            String blockerId
    );

    // Lấy danh sách người đã chặn user
    List<UserBlock> findByBlockedId(
            String blockedId
    );

    // Bỏ chặn người dùng
    long deleteByBlockerIdAndBlockedId(
            String blockerId,
            String blockedId
    );

    // Kiểm tra quan hệ chặn theo cả hai chiều
    @Query(
        value = "{ '$or': [ " +
                "{ 'blockerId': ?0, 'blockedId': ?1 }, " +
                "{ 'blockerId': ?1, 'blockedId': ?0 } " +
                "] }",
        exists = true
    )
    boolean existsBlockBetween(
            String userId1,
            String userId2
    );

    // Lấy tất cả quan hệ chặn liên quan đến user
    @Query("{ '$or': [ " +
           "{ 'blockerId': ?0 }, " +
           "{ 'blockedId': ?0 } " +
           "] }")
    List<UserBlock> findAllBlocksByUserId(
            String userId
    );
    long countByBlockerId(String blockerId);
}
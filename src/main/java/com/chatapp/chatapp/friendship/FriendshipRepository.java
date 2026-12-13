package com.chatapp.chatapp.friendship;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository
        extends MongoRepository<Friendship, String> {

    // Tìm quan hệ giữa hai người dùng
    Optional<Friendship> findByUserPairKey(
            String userPairKey
    );

    // Kiểm tra quan hệ đã tồn tại chưa
    boolean existsByUserPairKey(
            String userPairKey
    );

    // Lấy danh sách lời mời đã nhận
    List<Friendship> findByReceiverIdAndStatusOrderByUpdatedAtDesc(
            String receiverId,
            FriendshipStatus status
    );

    // Lấy danh sách lời mời đã gửi
    List<Friendship> findByRequesterIdAndStatusOrderByUpdatedAtDesc(
            String requesterId,
            FriendshipStatus status
    );

    // Lấy danh sách bạn bè của người dùng
    @Query(
        value = "{ 'status': 'ACCEPTED', " +
                "'$or': [ " +
                "{ 'requesterId': ?0 }, " +
                "{ 'receiverId': ?0 } " +
                "] }",
        sort = "{ 'acceptedAt': -1 }"
    )
    List<Friendship> findFriendsByUserId(
            String userId
    );

    // Đếm số lượng bạn bè
    @Query(
        value = "{ 'status': 'ACCEPTED', " +
                "'$or': [ " +
                "{ 'requesterId': ?0 }, " +
                "{ 'receiverId': ?0 } " +
                "] }",
        count = true
    )
    long countFriendsByUserId(
            String userId
    );
    
    List<Friendship> findByUserPairKeyIn(
            List<String> userPairKeys
    );
}
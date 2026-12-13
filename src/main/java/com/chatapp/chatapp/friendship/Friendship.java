package com.chatapp.chatapp.friendship;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "friendships")
public class Friendship {

    @Id
    private String id;

    @Indexed
    private String requesterId;

    @Indexed
    private String receiverId;

    @Indexed(unique = true)
    private String userPairKey;

    private FriendshipStatus status;

    private Instant createdAt;

    private Instant updatedAt;

    private Instant acceptedAt;

    public Friendship() {
    }

    public Friendship(
            String requesterId,
            String receiverId
    ) {
        this.requesterId = requesterId;
        this.receiverId = receiverId;
        this.userPairKey = generateUserPairKey(
                requesterId,
                receiverId
        );

        this.status = FriendshipStatus.PENDING;

        Instant now = Instant.now();

        this.createdAt = now;
        this.updatedAt = now;
        this.acceptedAt = null;
    }

    // Tạo khóa duy nhất cho cặp người dùng
    public static String generateUserPairKey(
            String userId1,
            String userId2
    ) {
        if (userId1 == null || userId2 == null
                || userId1.isBlank() || userId2.isBlank()) {
            throw new IllegalArgumentException(
                    "User IDs cannot be empty"
            );
        }

        if (userId1.equals(userId2)) {
            throw new IllegalArgumentException(
                    "Cannot create friendship with yourself"
            );
        }

        if (userId1.compareTo(userId2) < 0) {
            return userId1 + ":" + userId2;
        }

        return userId2 + ":" + userId1;
    }

    // Getter và Setter

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRequesterId() {
        return requesterId;
    }

    public void setRequesterId(String requesterId) {
        this.requesterId = requesterId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }

    public String getUserPairKey() {
        return userPairKey;
    }

    public FriendshipStatus getStatus() {
        return status;
    }

    public void setStatus(FriendshipStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(Instant acceptedAt) {
        this.acceptedAt = acceptedAt;
    }
}
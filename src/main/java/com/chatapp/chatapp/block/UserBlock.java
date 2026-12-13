package com.chatapp.chatapp.block;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "user_blocks")
@CompoundIndex(
        name = "unique_user_block",
        def = "{'blockerId': 1, 'blockedId': 1}",
        unique = true
)
public class UserBlock {

    @Id
    private String id;

    @Indexed
    private String blockerId;

    @Indexed
    private String blockedId;

    private Instant createdAt;

    public UserBlock() {
    }

    public UserBlock(
            String blockerId,
            String blockedId
    ) {
        this.blockerId = blockerId;
        this.blockedId = blockedId;
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getBlockerId() {
        return blockerId;
    }

    public void setBlockerId(String blockerId) {
        this.blockerId = blockerId;
    }

    public String getBlockedId() {
        return blockedId;
    }

    public void setBlockedId(String blockedId) {
        this.blockedId = blockedId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
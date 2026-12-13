package com.chatapp.chatapp.reaction;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ReactionRepository
        extends MongoRepository<MessageReaction, String> {

    Optional<MessageReaction> findByMessageIdAndUserId(
            String messageId,
            String userId
    );

    List<MessageReaction> findByMessageId(
            String messageId
    );

    List<MessageReaction> findByMessageIdIn(
            List<String> messageIds
    );

    long deleteByMessageIdAndUserId(
            String messageId,
            String userId
    );

    long deleteByMessageId(
            String messageId
    );

    long deleteByConversationId(
            String conversationId
    );
}
package com.chatapp.chatapp.conversation;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository
                extends MongoRepository<Conversation, String> {

        List<Conversation> findByMemberIdsContainingAndDeletedFalseOrderByUpdatedAtDesc(
                        String userId);

        List<Conversation> findByTypeAndMemberIdsContainingAndDeletedFalse(
                        String type,
                        String userId);

        Optional<Conversation> findByIdAndMemberIdsContainingAndDeletedFalse(
                        String id,
                        String userId);

        Optional<Conversation> findByIdAndDeletedFalse(
                        String id);

        // Lấy các cuộc trò chuyện mà user là thành viên
        @Query("{ 'memberIds': ?0, 'deleted': false }")
        List<Conversation> findSearchableConversations(
                        String userId);

        // Tìm kiếm cuộc trò chuyện
        @Query(value = "{ " +
                        "'memberIds': ?0, " +
                        "'deleted': false, " +
                        "'$or': [ " +
                        "  { " +
                        "    'type': 'GROUP', " +
                        "    'name': { '$regex': ?1, '$options': 'i' } " +
                        "  }, " +
                        "  { " +
                        "    'type': 'PRIVATE', " +
                        "    'memberIds': { '$in': ?2 } " +
                        "  } " +
                        "] }")
        Page<Conversation> searchConversations(
                        String currentUserId,
                        String keywordPattern,
                        List<String> matchedUserIds,
                        Pageable pageable);
}
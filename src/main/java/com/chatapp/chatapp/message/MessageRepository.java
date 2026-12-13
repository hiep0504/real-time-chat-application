package com.chatapp.chatapp.message;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MessageRepository
                extends MongoRepository<Message, String> {
        @Query(value = "{ " +
                        "'conversationId': { '$in': ?0 }, " +
                        "'deleted': false, " +
                        "'type': 'TEXT', " +
                        "'content': { '$regex': ?1, '$options': 'i' } " +
                        "}")
        Page<Message> searchMessages(
                        List<String> conversationIds,
                        String keywordPattern,
                        Pageable pageable);

        // Lấy lịch sử tin nhắn theo conversation
        // Chỉ lấy tin nhắn chưa bị xóa
        Page<Message> findByConversationIdAndDeletedFalse(
                        String conversationId,
                        Pageable pageable);

        Optional<Message> findFirstByConversationIdAndDeletedFalseOrderByCreatedAtDescIdDesc(
                        String conversationId);

        long countByConversationIdAndDeletedFalseAndSenderIdNot(
                        String conversationId,
                        String senderId);
}
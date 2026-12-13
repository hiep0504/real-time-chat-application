package com.chatapp.chatapp.message;

import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class ReplyService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;

    public ReplyService(
            MessageRepository messageRepository,
            UserRepository userRepository,
            MongoTemplate mongoTemplate
    ) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public ReplyInfo createReplyInfo(
            String conversationId,
            String replyToMessageId
    ) {

        // 1. Tin nhắn thông thường, không có reply
        if (replyToMessageId == null
                || replyToMessageId.isBlank()) {
            return null;
        }

        // 2. Tìm tin nhắn gốc
        Message originalMessage = messageRepository
                .findById(replyToMessageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Original message not found"
                        )
                );

        // 3. Kiểm tra cùng conversation
        if (!conversationId.equals(
                originalMessage.getConversationId()
        )) {
            throw new IllegalArgumentException(
                    "Cannot reply to a message from another conversation"
            );
        }

        // 4. Không cho phép reply tin nhắn đã xóa
        if (originalMessage.isDeleted()) {
            throw new IllegalArgumentException(
                    "Cannot reply to a deleted message"
            );
        }

        // 5. Lấy thông tin người gửi tin nhắn gốc
        String senderName = userRepository
                .findById(originalMessage.getSenderId())
                .map(User::getUsername)
                .orElse("Unknown user");

        // 6. Tạo nội dung xem trước
        String type = originalMessage.getType().toString();

        String preview = switch (type) {
            case "IMAGE" -> "Đã gửi một hình ảnh";
            case "FILE" -> "Đã gửi một tệp đính kèm";
            default -> originalMessage.getContent();
        };

        // 7. Tạo snapshot
        return new ReplyInfo(
                originalMessage.getId(),
                originalMessage.getSenderId(),
                senderName,
                type,
                preview
        );
    }
    public void markOriginalMessageDeleted(
            String conversationId,
            String messageId
    ) {

        Query query = new Query(
                Criteria.where("conversationId")
                        .is(conversationId)
                        .and("replyTo.messageId")
                        .is(messageId)
        );

        Update update = new Update()
                .set("replyTo.deleted", true)
                .set("replyTo.content", null);

        mongoTemplate.updateMulti(
                query,
                update,
                Message.class
        );
    }
}
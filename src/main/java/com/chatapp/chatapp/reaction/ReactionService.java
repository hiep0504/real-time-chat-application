package com.chatapp.chatapp.reaction;

import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.message.Message;
import com.chatapp.chatapp.message.MessageRepository;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import com.chatapp.chatapp.reaction.dto.ReactionRequest;
import com.chatapp.chatapp.reaction.dto.ReactionResponse;
import com.chatapp.chatapp.reaction.dto.ReactionEvent;

import org.springframework.stereotype.Service;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReactionService {

    private final ReactionRepository reactionRepository;
    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    public ReactionService(
            ReactionRepository reactionRepository,
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            UserRepository userRepository,
            MongoTemplate mongoTemplate,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.reactionRepository = reactionRepository;
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.mongoTemplate = mongoTemplate;
        this.messagingTemplate = messagingTemplate;
    }

    // ========================================
    // 1. ADD OR UPDATE REACTION
    // ========================================

    public ReactionResponse addOrUpdateReaction(
            String currentUserEmail,
            String messageId,
            ReactionRequest request
    ) {

        // Kiểm tra request
        if (request == null || request.type() == null) {
            throw new IllegalArgumentException(
                    "Reaction type is required"
            );
        }

        // Lấy người đang đăng nhập
        User currentUser = getCurrentUser(currentUserEmail);

        // Kiểm tra quyền truy cập tin nhắn
        Message message = validateAccess(
                messageId,
                currentUser.getId()
        );

        Instant now = Instant.now();

        Query query = new Query(
                Criteria.where("messageId").is(messageId)
                        .and("userId").is(currentUser.getId())
        );

        // Thử thêm mới hoặc cập nhật reaction hiện có
        // bằng thao tác atomic.
        Update update = new Update()
                .set("type", request.type())
                .set("updatedAt", now)
                .setOnInsert("messageId", messageId)
                .setOnInsert("userId", currentUser.getId())
                .setOnInsert(
                        "conversationId",
                        message.getConversationId()
                )
                .setOnInsert("createdAt", now);

        MessageReaction previousReaction;

        try {

            previousReaction = mongoTemplate.findAndModify(
                    query,
                    update,
                    FindAndModifyOptions.options()
                            .upsert(true)
                            .returnNew(false),
                    MessageReaction.class
            );

        } catch (DuplicateKeyException exception) {

            // Xử lý trường hợp hai request đồng thời
            // cùng tạo reaction cho một user và message.
            previousReaction = mongoTemplate.findAndModify(
                    query,
                    update,
                    FindAndModifyOptions.options()
                            .upsert(true)
                            .returnNew(false),
                    MessageReaction.class
            );
        }

        MessageReaction savedReaction = reactionRepository
                .findByMessageIdAndUserId(
                        messageId,
                        currentUser.getId()
                )
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Reaction no longer exists"
                        )
                );

        // Xác định loại event
        if (previousReaction == null) {

            broadcastReaction(
                    "REACTION_ADDED",
                    message,
                    currentUser.getId(),
                    request.type()
            );

        } else if (previousReaction.getType() != request.type()) {

            broadcastReaction(
                    "REACTION_UPDATED",
                    message,
                    currentUser.getId(),
                    request.type()
            );
        }

        return toResponse(savedReaction, currentUser);
    }

    // ========================================
    // 2. REMOVE REACTION
    // ========================================

    public void removeReaction(
            String currentUserEmail,
            String messageId
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        Message message = validateAccess(
                messageId,
                currentUser.getId()
        );

        Query query = new Query(
                Criteria.where("messageId").is(messageId)
                        .and("userId").is(currentUser.getId())
        );

        // Xóa và lấy reaction cũ trong một thao tác atomic
        MessageReaction removedReaction =
                mongoTemplate.findAndRemove(
                        query,
                        MessageReaction.class
                );

        // Nếu chưa thả reaction thì không cần làm gì
        if (removedReaction == null) {
            return;
        }

        broadcastReaction(
                "REACTION_REMOVED",
                message,
                currentUser.getId(),
                removedReaction.getType()
        );
    }

    // ========================================
    // 3. GET REACTIONS
    // ========================================

    public List<ReactionResponse> getReactions(
            String currentUserEmail,
            String messageId
    ) {

        User currentUser = getCurrentUser(currentUserEmail);

        validateAccess(
                messageId,
                currentUser.getId()
        );

        List<MessageReaction> reactions =
                reactionRepository.findByMessageId(messageId);

        if (reactions.isEmpty()) {
            return List.of();
        }

        // Lấy danh sách userId không trùng lặp
        List<String> userIds = reactions.stream()
                .map(MessageReaction::getUserId)
                .distinct()
                .toList();

        // Lấy thông tin user trong một lần truy vấn
        Map<String, User> userMap = userRepository
                .findAllById(userIds)
                .stream()
                .collect(Collectors.toMap(
                        User::getId,
                        Function.identity()
                ));

        return reactions.stream()
                .map(reaction -> toResponse(
                        reaction,
                        userMap.get(reaction.getUserId())
                ))
                .toList();
    }

    // ========================================
    // 4. GET CURRENT USER
    // ========================================

    private User getCurrentUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Current user not found"
                        )
                );
    }

    // ========================================
    // 5. VALIDATE ACCESS
    // ========================================

    private Message validateAccess(
            String messageId,
            String userId
    ) {

        if (messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException(
                    "Message ID is required"
            );
        }

        Message message = messageRepository
                .findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found or access denied"
                        )
                );

        // Kiểm tra quyền thành viên
        conversationRepository
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        message.getConversationId(),
                        userId
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found or access denied"
                        )
                );

        // Không cho phép reaction tin nhắn đã xóa
        if (message.isDeleted()) {
            throw new IllegalArgumentException(
                    "Cannot react to a deleted message"
            );
        }

        return message;
    }

    // ========================================
    // 6. BROADCAST WEBSOCKET EVENT
    // ========================================

    private void broadcastReaction(
            String event,
            Message message,
            String userId,
            ReactionType type
    ) {

        ReactionEvent reactionEvent = new ReactionEvent(
                event,
                message.getConversationId(),
                message.getId(),
                userId,
                type,
                Instant.now()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/"
                        + message.getConversationId()
                        + "/reactions",
                reactionEvent
        );
    }

    // ========================================
    // 7. CONVERT ENTITY TO DTO
    // ========================================

    private ReactionResponse toResponse(
            MessageReaction reaction,
            User user
    ) {

        return new ReactionResponse(
                reaction.getId(),
                reaction.getMessageId(),
                reaction.getConversationId(),
                reaction.getUserId(),
                user != null ? user.getUsername() : null,
                user != null ? user.getAvatar() : null,
                reaction.getType(),
                reaction.getCreatedAt(),
                reaction.getUpdatedAt()
        );
    }
}
package com.chatapp.chatapp.typing;

import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;
import com.chatapp.chatapp.typing.dto.TypingRequest;
import com.chatapp.chatapp.typing.dto.TypingResponse;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class TypingService {

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public TypingService(
            UserRepository userRepository,
            ConversationRepository conversationRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public void handleTyping(
            String currentUserEmail,
            TypingRequest request
    ) {

        // 1. Kiểm tra conversationId
        if (request == null
                || request.conversationId() == null
                || request.conversationId().isBlank()) {

            throw new IllegalArgumentException(
                    "Conversation ID is required"
            );
        }

        // 2. Lấy người dùng hiện tại
        User currentUser = userRepository
                .findByEmail(currentUserEmail)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Current user not found"
                        )
                );

        // 3. Kiểm tra quyền thành viên
        Conversation conversation = conversationRepository
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        request.conversationId(),
                        currentUser.getId()
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Conversation not found or access denied"
                        )
                );

        // 4. Tạo TypingResponse
        TypingResponse response = new TypingResponse(
                conversation.getId(),
                currentUser.getId(),
                currentUser.getUsername(),
                request.typing()
        );

        // 5. Broadcast trạng thái đang nhập
        messagingTemplate.convertAndSend(
                "/topic/conversations/"
                        + conversation.getId()
                        + "/typing",
                response
        );
    }
}
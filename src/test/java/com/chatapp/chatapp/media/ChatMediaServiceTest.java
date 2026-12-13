
package com.chatapp.chatapp.media;

import com.chatapp.chatapp.common.service.CloudinaryService;
import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.message.Message;
import com.chatapp.chatapp.message.MessageRepository;
import com.chatapp.chatapp.message.ReplyService;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;
import com.chatapp.chatapp.notification.NotificationService;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatMediaServiceTest {

    private CloudinaryService cloudinaryService;
    private ConversationRepository conversationRepository;
    private MessageRepository messageRepository;
    private UserRepository userRepository;
    private SimpMessagingTemplate messagingTemplate;
    private NotificationService notificationService;
    private MongoTemplate mongoTemplate;
    private ReplyService replyService;
    private ChatMediaService chatMediaService;

    private User currentUser;
    private Conversation conversation;

    private final String email = "test@example.com";
    private final String userId = "user123";
    private final String conversationId = "conversation123";

    private final String imageUrl =
            "https://res.cloudinary.com/demo/image/upload/v123/"
                    + "chatapp/messages/images/test-image.png";

    @BeforeEach
    void setUp() {

        cloudinaryService = mock(CloudinaryService.class);
        conversationRepository = mock(ConversationRepository.class);
        messageRepository = mock(MessageRepository.class);
        userRepository = mock(UserRepository.class);
        messagingTemplate = mock(SimpMessagingTemplate.class);

        notificationService = mock(NotificationService.class);
        mongoTemplate = mock(MongoTemplate.class);
        replyService = mock(ReplyService.class);

        chatMediaService = new ChatMediaService(
                cloudinaryService,
                conversationRepository,
                messageRepository,
                userRepository,
                messagingTemplate,
                notificationService,
                mongoTemplate,
                replyService
        );

        currentUser = mock(User.class);
        conversation = mock(Conversation.class);

        when(currentUser.getId()).thenReturn(userId);
        when(conversation.getId()).thenReturn(conversationId);

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(currentUser));

        when(conversationRepository
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        conversationId,
                        userId
                ))
                .thenReturn(Optional.of(conversation));
        }

    private MockMultipartFile createTestImage() {
        return new MockMultipartFile(
                "file",
                "test.png",
                "image/png",
                new byte[]{
                        (byte) 0x89, 0x50, 0x4E, 0x47,
                        0x0D, 0x0A, 0x1A, 0x0A
                }
        );
    }

    @Test
    void sendImage_success_shouldSaveBroadcastAndNotify()
                throws IOException {

        MockMultipartFile file = createTestImage();

        when(cloudinaryService.uploadChatImage(file))
                .thenReturn(imageUrl);

        when(messageRepository.save(any(Message.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0)
                );

        Message result = chatMediaService.sendImage(
                email,
                conversationId,
                file
        );

        // 1. Kiểm tra kết quả
        assertNotNull(result);
        assertEquals("IMAGE", result.getType());
        assertEquals(imageUrl, result.getContent());

        // 2. Kiểm tra lưu tin nhắn
        verify(messageRepository).save(any(Message.class));

        // 3. Kiểm tra chỉ cập nhật updatedAt
        ArgumentCaptor<Update> updateCaptor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                updateCaptor.capture(),
                eq(Conversation.class)
        );

        assertEquals(
                java.util.Set.of("$max"),
                updateCaptor.getValue()
                        .getUpdateObject().keySet()
        );

        assertEquals(
                java.util.Set.of("updatedAt"),
                updateCaptor.getValue()
                        .getUpdateObject()
                        .get("$max", org.bson.Document.class)
                        .keySet()
        );

        // 4. Không lưu lại toàn bộ conversation
        verify(conversationRepository, never())
                .save(any(Conversation.class));

        // 5. Kiểm tra broadcast
        verify(messagingTemplate).convertAndSend(
                eq("/topic/conversations/" + conversationId),
                any(Message.class)
        );

        // 6. Kiểm tra gửi notification
        verify(notificationService).notifyNewMessage(
                conversation,
                result,
                currentUser
        );

        // 7. Không rollback nếu thành công
        verify(cloudinaryService, never())
                .deleteChatImage(anyString());
        }

    @Test
    void sendImage_mongoDbFails_shouldDeleteCloudinaryImage()
            throws IOException {

        MockMultipartFile file = createTestImage();

        when(cloudinaryService.uploadChatImage(file))
                .thenReturn(imageUrl);

        when(messageRepository.save(any(Message.class)))
                .thenThrow(
                        new RuntimeException("MongoDB save failed")
                );

        when(cloudinaryService.deleteChatImage(imageUrl))
                .thenReturn(true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> chatMediaService.sendImage(
                        email,
                        conversationId,
                        file
                )
        );

        assertEquals(
                "MongoDB save failed",
                exception.getMessage()
        );

        verify(cloudinaryService, times(1))
                .deleteChatImage(imageUrl);

        verify(conversationRepository, never())
                .save(any(Conversation.class));

        verifyNoInteractions(
                messagingTemplate,
                notificationService,
                mongoTemplate
        );
    }

    @Test
    void sendImage_cleanupFails_shouldPreserveOriginalError()
            throws IOException {

        MockMultipartFile file = createTestImage();

        when(cloudinaryService.uploadChatImage(file))
                .thenReturn(imageUrl);

        when(messageRepository.save(any(Message.class)))
                .thenThrow(
                        new RuntimeException("MongoDB save failed")
                );

        when(cloudinaryService.deleteChatImage(imageUrl))
                .thenThrow(
                        new IOException("Cloudinary delete failed")
                );

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> chatMediaService.sendImage(
                        email,
                        conversationId,
                        file
                )
        );

        assertEquals(
                "MongoDB save failed",
                exception.getMessage()
        );

        assertEquals(1, exception.getSuppressed().length);

        assertInstanceOf(
                IOException.class,
                exception.getSuppressed()[0]
        );

        verify(cloudinaryService)
                .deleteChatImage(imageUrl);

        verifyNoInteractions(
                messagingTemplate,
                notificationService,
                mongoTemplate
        );
    }

    @Test
    void sendFile_success_shouldSaveBroadcastAndNotify()
                throws IOException {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.pdf",
                "application/pdf",
                "%PDF-1.4".getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                )
        );

        String fileUrl =
                "https://res.cloudinary.com/demo/raw/upload/document.pdf";

        when(cloudinaryService.uploadChatFile(file))
                .thenReturn(fileUrl);

        when(messageRepository.save(any(Message.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0)
                );

        Message result = chatMediaService.sendFile(
                email,
                conversationId,
                file
        );

        // 1. Kiểm tra kết quả
        assertNotNull(result);
        assertEquals("FILE", result.getType());
        assertEquals(fileUrl, result.getContent());
        assertEquals("document.pdf", result.getFileName());

        // 2. Kiểm tra lưu tin nhắn
        verify(messageRepository).save(any(Message.class));

        // 3. Kiểm tra cập nhật conversation
        verify(mongoTemplate).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(Conversation.class)
        );

        verify(conversationRepository, never())
                .save(any(Conversation.class));

        // 4. Kiểm tra broadcast
        verify(messagingTemplate).convertAndSend(
                eq("/topic/conversations/" + conversationId),
                any(Message.class)
        );

        // 5. Kiểm tra notification
        verify(notificationService).notifyNewMessage(
                conversation,
                result,
                currentUser
        );

        // 6. Không rollback khi thành công
        verify(cloudinaryService, never())
                .deleteChatFile(anyString());
        }

}

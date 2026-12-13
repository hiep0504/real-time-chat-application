package com.chatapp.chatapp.typing;

import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.conversation.ConversationRepository;
import com.chatapp.chatapp.typing.dto.TypingRequest;
import com.chatapp.chatapp.typing.dto.TypingResponse;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TypingServiceTest {

    private UserRepository userRepository;
    private ConversationRepository conversationRepository;
    private SimpMessagingTemplate messagingTemplate;

    private TypingService typingService;

    private User user;
    private Conversation conversation;

    private static final String EMAIL = "user@gmail.com";
    private static final String USER_ID = "user-001";
    private static final String USERNAME = "testUser";
    private static final String CONVERSATION_ID = "conversation-001";

    private static final String TYPING_TOPIC =
            "/topic/conversations/" + CONVERSATION_ID + "/typing";

    @BeforeEach
    void setUp() {

        userRepository = mock(UserRepository.class);

        conversationRepository =
                mock(ConversationRepository.class);

        messagingTemplate =
                mock(SimpMessagingTemplate.class);

        typingService = new TypingService(
                userRepository,
                conversationRepository,
                messagingTemplate
        );

        user = mock(User.class);

        conversation = mock(Conversation.class);
    }

    private void mockValidMember() {

        when(user.getId()).thenReturn(USER_ID);

        when(user.getUsername()).thenReturn(USERNAME);

        when(conversation.getId())
                .thenReturn(CONVERSATION_ID);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(conversationRepository
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        CONVERSATION_ID,
                        USER_ID
                ))
                .thenReturn(Optional.of(conversation));
    }

    // ========================================
    // TEST 1: START TYPING
    // ========================================

    @Test
    void shouldBroadcastStartTyping() {

        mockValidMember();

        TypingRequest request = new TypingRequest(
                CONVERSATION_ID,
                true
        );

        typingService.handleTyping(EMAIL, request);

        TypingResponse expected = new TypingResponse(
                CONVERSATION_ID,
                USER_ID,
                USERNAME,
                true
        );

        verify(messagingTemplate, times(1))
                .convertAndSend(
                        TYPING_TOPIC,
                        expected
                );

        verifyNoMoreInteractions(messagingTemplate);
    }

    // ========================================
    // TEST 2: STOP TYPING
    // ========================================

    @Test
    void shouldBroadcastStopTyping() {

        mockValidMember();

        TypingRequest request = new TypingRequest(
                CONVERSATION_ID,
                false
        );

        typingService.handleTyping(EMAIL, request);

        TypingResponse expected = new TypingResponse(
                CONVERSATION_ID,
                USER_ID,
                USERNAME,
                false
        );

        verify(messagingTemplate, times(1))
                .convertAndSend(
                        TYPING_TOPIC,
                        expected
                );

        verifyNoMoreInteractions(messagingTemplate);
    }

    // ========================================
    // TEST 3: USER NOT FOUND
    // ========================================

    @Test
    void shouldRejectWhenUserNotFound() {

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        TypingRequest request = new TypingRequest(
                CONVERSATION_ID,
                true
        );

        assertThrows(
                IllegalStateException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        request
                )
        );

        verifyNoInteractions(
                conversationRepository,
                messagingTemplate
        );
    }

    // ========================================
    // TEST 4: USER IS NOT A MEMBER
    // ========================================

    @Test
    void shouldRejectWhenUserIsNotConversationMember() {

        when(user.getId()).thenReturn(USER_ID);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(conversationRepository
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        CONVERSATION_ID,
                        USER_ID
                ))
                .thenReturn(Optional.empty());

        TypingRequest request = new TypingRequest(
                CONVERSATION_ID,
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        request
                )
        );

        verifyNoInteractions(messagingTemplate);
    }

    // ========================================
    // TEST 5: NULL REQUEST
    // ========================================

    @Test
    void shouldRejectNullRequest() {

        assertThrows(
                IllegalArgumentException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        null
                )
        );

        verifyNoInteractions(
                userRepository,
                conversationRepository,
                messagingTemplate
        );
    }

    // ========================================
    // TEST 6: NULL CONVERSATION ID
    // ========================================

    @Test
    void shouldRejectNullConversationId() {

        TypingRequest request = new TypingRequest(
                null,
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        request
                )
        );

        verifyNoInteractions(
                userRepository,
                conversationRepository,
                messagingTemplate
        );
    }

    // ========================================
    // TEST 7: EMPTY CONVERSATION ID
    // ========================================

    @Test
    void shouldRejectEmptyConversationId() {

        TypingRequest request = new TypingRequest(
                "",
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        request
                )
        );

        verifyNoInteractions(
                userRepository,
                conversationRepository,
                messagingTemplate
        );
    }

    // ========================================
    // TEST 8: BLANK CONVERSATION ID
    // ========================================

    @Test
    void shouldRejectBlankConversationId() {

        TypingRequest request = new TypingRequest(
                "   ",
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> typingService.handleTyping(
                        EMAIL,
                        request
                )
        );

        verifyNoInteractions(
                userRepository,
                conversationRepository,
                messagingTemplate
        );
    }

    // ========================================
    // TEST 9: NO DATABASE WRITE
    // ========================================

    @Test
    void shouldNotWriteToDatabaseWhenTyping() {

        mockValidMember();

        TypingRequest request = new TypingRequest(
                CONVERSATION_ID,
                true
        );

        typingService.handleTyping(EMAIL, request);

        verify(userRepository)
                .findByEmail(EMAIL);

        verify(conversationRepository)
                .findByIdAndMemberIdsContainingAndDeletedFalse(
                        CONVERSATION_ID,
                        USER_ID
                );

        verifyNoMoreInteractions(
                userRepository,
                conversationRepository
        );
    }
}
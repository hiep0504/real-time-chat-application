package com.chatapp.chatapp.typing;

import com.chatapp.chatapp.typing.dto.TypingRequest;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class TypingController {

    private final TypingService typingService;

    public TypingController(
            TypingService typingService
    ) {
        this.typingService = typingService;
    }

    @MessageMapping("/chat.typing")
    public void handleTyping(
            @Payload TypingRequest request,
            Principal principal
    ) {

        // 1. Kiểm tra xác thực
        if (principal == null) {
            throw new IllegalStateException(
                    "Unauthenticated user"
            );
        }

        // 2. Chuyển request xuống Service
        typingService.handleTyping(
                principal.getName(),
                request
        );
    }
}
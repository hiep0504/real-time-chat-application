package com.chatapp.chatapp.common.exception;

import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.web.bind.annotation.ControllerAdvice;

import java.time.Instant;
import java.util.Map;

@ControllerAdvice
public class WebSocketExceptionHandler {

    @MessageExceptionHandler(IllegalArgumentException.class)
    @SendToUser(value = "/queue/errors", broadcast = false)
    public Map<String, Object> handleIllegalArgument(
            IllegalArgumentException exception
    ) {

        return Map.of(
                "event", "ERROR",
                "message", exception.getMessage() != null
                        ? exception.getMessage()
                        : "Invalid request",
                "timestamp", Instant.now().toString()
        );
    }
}
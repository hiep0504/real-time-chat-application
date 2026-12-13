package com.chatapp.chatapp.presence;

import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;
import java.time.Instant;
import java.security.Principal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Component
public class PresenceEventListener {

        private final UserPresenceService userPresenceService;
        private final UserRepository userRepository;
        private final SimpMessagingTemplate messagingTemplate;

        public PresenceEventListener(
                        UserPresenceService userPresenceService,
                        UserRepository userRepository,
                        SimpMessagingTemplate messagingTemplate) {
                this.userPresenceService = userPresenceService;
                this.userRepository = userRepository;
                this.messagingTemplate = messagingTemplate;
        }

        @EventListener
        public void handleSessionConnected(SessionConnectedEvent event) {

                StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());

                String sessionId = accessor.getSessionId();

                Principal principal = event.getUser();

                if (sessionId == null || principal == null) {
                        return;
                }

                String email = principal.getName();

                User user = userRepository.findByEmail(email)
                                .orElse(null);

                if (user == null) {
                        return;
                }

                boolean becameOnline = userPresenceService.userConnected(
                                user.getId(),
                                sessionId);

                if (becameOnline) {

                        Map<String, Object> eventData = Map.of(
                                        "event", "USER_ONLINE",
                                        "userId", user.getId(),
                                        "online", true);

                        messagingTemplate.convertAndSend(
                                        "/topic/presence",
                                        (Object) eventData);

                        System.out.println(
                                        "[PRESENCE] User ONLINE: " + email);
                }
        }

        @EventListener
        public void handleSessionDisconnected(SessionDisconnectEvent event) {

                String sessionId = event.getSessionId();

                if (sessionId == null) {
                        return;
                }

                // 1. Lấy userId từ session
                String userId = userPresenceService
                                .getUserIdBySession(sessionId);

                if (userId == null) {
                        return;
                }

                // 2. Xóa session khỏi RAM
                boolean becameOffline = userPresenceService.userDisconnected(sessionId);

                // 3. Chỉ xử lý khi user offline hoàn toàn
                if (becameOffline) {

                        // Khai báo biến ở đây để các đoạn bên dưới cùng sử dụng
                        Instant disconnectedAt = Instant.now();

                        // 4. Cập nhật lastSeen vào MongoDB
                        userRepository.findById(userId).ifPresent(user -> {
                                user.setLastSeen(disconnectedAt);
                                userRepository.save(user);
                        });

                        // 5. Broadcast trạng thái OFFLINE
                        Map<String, Object> eventData = Map.of(
                                        "event", "USER_OFFLINE",
                                        "userId", userId,
                                        "online", false,
                                        "lastSeen", VN_FORMATTER.format(disconnectedAt));

                        messagingTemplate.convertAndSend(
                                        "/topic/presence",
                                        (Object) eventData);

                        // 6. In log
                        System.out.println(
                                        "[PRESENCE] User OFFLINE: " + userId
                                                        + " | Last Seen: " + disconnectedAt);
                }
        }

        private static final DateTimeFormatter VN_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

}

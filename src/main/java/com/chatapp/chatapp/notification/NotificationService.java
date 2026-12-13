package com.chatapp.chatapp.notification;

import com.chatapp.chatapp.conversation.Conversation;
import com.chatapp.chatapp.message.Message;
import com.chatapp.chatapp.notification.dto.NotificationResponse;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(
            UserRepository userRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public void notifyNewMessage(
            Conversation conversation,
            Message message,
            User sender
    ) {

        // 1. Lấy danh sách người nhận, ngoại trừ người gửi
        List<String> receiverIds = conversation.getMemberIds()
                .stream()
                .filter(memberId ->
                        !memberId.equals(sender.getId())
                )
                .distinct()
                .toList();

        if (receiverIds.isEmpty()) {
            return;
        }

        // 2. Lấy thông tin người nhận
        List<User> receivers =
                userRepository.findAllById(receiverIds);

        // 3. Tạo nội dung xem trước
        String preview = createMessagePreview(message);

        // 4. Tạo dữ liệu thông báo
        NotificationResponse notification =
                new NotificationResponse(
                        "NEW_MESSAGE",
                        conversation.getId(),
                        conversation.getType(),
                        conversation.getName(),
                        message.getId(),
                        sender.getId(),
                        sender.getUsername(),
                        sender.getAvatar(),
                        message.getType(),
                        preview,
                        message.getCreatedAt()
                );

        // 5. Gửi thông báo đến từng người nhận
        for (User receiver : receivers) {

            messagingTemplate.convertAndSendToUser(
                    receiver.getEmail(),
                    "/queue/notifications",
                    notification
            );
        }
    }

    private String createMessagePreview(Message message) {

        return switch (message.getType()) {

            case "IMAGE" -> "Đã gửi một hình ảnh";

            case "FILE" -> "Đã gửi một tệp đính kèm";

            case "TEXT" -> {
                String content = message.getContent();

                if (content == null) {
                    yield "";
                }

                yield content.length() > 100
                        ? content.substring(0, 100) + "..."
                        : content;
            }

            default -> "Bạn có tin nhắn mới";
        };
    }
}
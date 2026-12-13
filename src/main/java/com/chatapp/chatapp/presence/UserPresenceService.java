package com.chatapp.chatapp.presence;

import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class UserPresenceService {

    // userId -> danh sách WebSocket sessionId
    private final ConcurrentHashMap<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    // sessionId -> userId
    private final ConcurrentHashMap<String, String> sessionUsers = new ConcurrentHashMap<>();

    // Thêm session khi user kết nối
    public boolean userConnected(
            String userId,
            String sessionId) {
        if (userId == null || sessionId == null) {
            throw new IllegalArgumentException(
                    "User ID and session ID cannot be null");
        }

        synchronized (this) {

            String previousUser = sessionUsers.putIfAbsent(sessionId, userId);

            // Session đã được ghi nhận
            if (previousUser != null) {
                return false;
            }

            Set<String> sessions = userSessions.computeIfAbsent(
                    userId,
                    key -> ConcurrentHashMap.newKeySet());

            boolean wasOffline = sessions.isEmpty();

            sessions.add(sessionId);

            // true khi user chuyển từ offline sang online
            return wasOffline;
        }
    }

    // Xóa session khi user ngắt kết nối
    public boolean userDisconnected(String sessionId) {

        if (sessionId == null) {
            return false;
        }

        synchronized (this) {

            String userId = sessionUsers.remove(sessionId);

            if (userId == null) {
                return false;
            }

            Set<String> sessions = userSessions.get(userId);

            if (sessions == null) {
                return false;
            }

            sessions.remove(sessionId);

            if (sessions.isEmpty()) {
                userSessions.remove(userId);

                // true khi user chuyển sang offline
                return true;
            }

            return false;
        }
    }

    // Kiểm tra user có đang online không
    public boolean isOnline(String userId) {

        Set<String> sessions = userSessions.get(userId);

        return sessions != null && !sessions.isEmpty();
    }

    // Đếm số phiên WebSocket của user
    public int getSessionCount(String userId) {

        Set<String> sessions = userSessions.get(userId);

        return sessions == null ? 0 : sessions.size();
    }

    // Lấy userId từ sessionId
    public String getUserIdBySession(String sessionId) {

        return sessionUsers.get(sessionId);
    }
}

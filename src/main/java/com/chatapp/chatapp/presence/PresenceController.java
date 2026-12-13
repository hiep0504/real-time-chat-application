package com.chatapp.chatapp.presence;

import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashSet;

@RestController
@RequestMapping("/api/presence")
public class PresenceController {

    private final UserPresenceService presenceService;
    private final UserRepository userRepository;

    private static final DateTimeFormatter VN_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public PresenceController(
            UserPresenceService presenceService,
            UserRepository userRepository
    ) {
        this.presenceService = presenceService;
        this.userRepository = userRepository;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<?> getPresence(
            @PathVariable String userId
    ) {
        User user = userRepository.findById(userId)
                .orElse(null);

        if (user == null) {
            return ResponseEntity.notFound().build();
        }

        boolean online = presenceService.isOnline(userId);

        String lastSeen = null;

        if (!online && user.getLastSeen() != null) {
            lastSeen = VN_FORMATTER.format(user.getLastSeen());
        }

        Map<String, Object> response = new HashMap<>();
        response.put("userId", userId);
        response.put("online", online);
        response.put("lastSeen", lastSeen);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/batch")
    public ResponseEntity<?> getBatchPresence(
            @RequestBody Map<String, List<String>> request
    ) {
        List<String> userIds = request.get("userIds");

        if (userIds == null || userIds.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "userIds must not be empty"));
        }

        if (userIds.size() > 100) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Maximum 100 users per request"));
        }

        List<Map<String, Object>> results = new ArrayList<>();

        for (String userId : new LinkedHashSet<>(userIds)) {
            if (userId == null || userId.isBlank()) {
                continue;
            }

            User user = userRepository.findById(userId).orElse(null);

            if (user == null) {
                continue;
            }

            boolean online = presenceService.isOnline(userId);

            Map<String, Object> item = new HashMap<>();
            item.put("userId", userId);
            item.put("online", online);
            item.put("lastSeen",
                    !online && user.getLastSeen() != null
                            ? VN_FORMATTER.format(user.getLastSeen())
                            : null);

            results.add(item);
        }

        return ResponseEntity.ok(Map.of("users", results));
    }
}

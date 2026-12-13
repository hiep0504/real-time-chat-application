package com.chatapp.chatapp.friendship;

import com.chatapp.chatapp.friendship.dto.FriendRequest;
import com.chatapp.chatapp.friendship.dto.FriendResponse;
import com.chatapp.chatapp.friendship.dto.FriendshipResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/friends")
public class FriendshipController {

    private final FriendshipService friendshipService;

    public FriendshipController(
            FriendshipService friendshipService
    ) {
        this.friendshipService = friendshipService;
    }

    // =====================================================
    // 1. GỬI LỜI MỜI KẾT BẠN
    // =====================================================

    @PostMapping("/requests")
    public ResponseEntity<FriendshipResponse> sendFriendRequest(
            Authentication authentication,
            @RequestBody FriendRequest request
    ) {

        FriendshipResponse response =
                friendshipService.sendFriendRequest(
                        authentication.getName(),
                        request.receiverId()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // =====================================================
    // 2. CHẤP NHẬN LỜI MỜI KẾT BẠN
    // =====================================================

    @PatchMapping("/requests/{friendshipId}/accept")
    public ResponseEntity<FriendshipResponse> acceptFriendRequest(
            Authentication authentication,
            @PathVariable String friendshipId
    ) {

        FriendshipResponse response =
                friendshipService.acceptFriendRequest(
                        authentication.getName(),
                        friendshipId
                );

        return ResponseEntity.ok(response);
    }

    // =====================================================
    // 3. TỪ CHỐI LỜI MỜI KẾT BẠN
    // =====================================================

    @PatchMapping("/requests/{friendshipId}/reject")
    public ResponseEntity<FriendshipResponse> rejectFriendRequest(
            Authentication authentication,
            @PathVariable String friendshipId
    ) {

        FriendshipResponse response =
                friendshipService.rejectFriendRequest(
                        authentication.getName(),
                        friendshipId
                );

        return ResponseEntity.ok(response);
    }

    // =====================================================
    // 4. THU HỒI LỜI MỜI KẾT BẠN
    // =====================================================

    @DeleteMapping("/requests/{friendshipId}")
    public ResponseEntity<FriendshipResponse> cancelFriendRequest(
            Authentication authentication,
            @PathVariable String friendshipId
    ) {

        FriendshipResponse response =
                friendshipService.cancelFriendRequest(
                        authentication.getName(),
                        friendshipId
                );

        return ResponseEntity.ok(response);
    }

    // =====================================================
    // 5. LẤY DANH SÁCH LỜI MỜI ĐÃ NHẬN
    // =====================================================

    @GetMapping("/requests/incoming")
    public ResponseEntity<List<FriendshipResponse>> getIncomingRequests(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                friendshipService.getIncomingRequests(
                        authentication.getName()
                )
        );
    }

    // =====================================================
    // 6. LẤY DANH SÁCH LỜI MỜI ĐÃ GỬI
    // =====================================================

    @GetMapping("/requests/outgoing")
    public ResponseEntity<List<FriendshipResponse>> getOutgoingRequests(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                friendshipService.getOutgoingRequests(
                        authentication.getName()
                )
        );
    }

    // =====================================================
    // 7. LẤY DANH SÁCH BẠN BÈ
    // =====================================================

    @GetMapping
    public ResponseEntity<List<FriendResponse>> getFriends(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                friendshipService.getFriends(
                        authentication.getName()
                )
        );
    }

    // =====================================================
    // 8. HỦY KẾT BẠN
    // =====================================================

    @DeleteMapping("/{userId}")
    public ResponseEntity<FriendshipResponse> unfriend(
            Authentication authentication,
            @PathVariable String userId
    ) {

        FriendshipResponse response =
                friendshipService.unfriend(
                        authentication.getName(),
                        userId
                );

        return ResponseEntity.ok(response);
    }

    // =====================================================
    // 9. KIỂM TRA TRẠNG THÁI QUAN HỆ
    // =====================================================

    @GetMapping("/status/{userId}")
    public ResponseEntity<Map<String, Object>> getFriendshipStatus(
            Authentication authentication,
            @PathVariable String userId
    ) {

        return ResponseEntity.ok(
                friendshipService.getFriendshipStatus(
                        authentication.getName(),
                        userId
                )
        );
    }

    // =====================================================
    // 10. ĐẾM SỐ LƯỢNG BẠN BÈ
    // =====================================================

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> countFriends(
            Authentication authentication
    ) {

        long count = friendshipService.countFriends(
                authentication.getName()
        );

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }
}
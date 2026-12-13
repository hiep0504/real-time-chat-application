package com.chatapp.chatapp.friendship;

import com.chatapp.chatapp.friendship.dto.*;
import com.chatapp.chatapp.presence.UserPresenceService;
import com.chatapp.chatapp.user.User;
import com.chatapp.chatapp.user.UserRepository;
import com.chatapp.chatapp.block.BlockRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static com.chatapp.chatapp.friendship.FriendshipStatus.*;

class FriendshipServiceTest {
    private FriendshipRepository repository;
    private UserRepository users;
    private MongoTemplate mongo;
    private SimpMessagingTemplate messaging;
    private UserPresenceService presence;
    private FriendshipService service;
    private BlockRepository blockRepository;
    private User a, b, c;
    private static final String A = "a@example.com", B = "b@example.com", C = "c@example.com";
    private static final String ID = "friendship-1";
    private static final String PAIR = Friendship.generateUserPairKey("a", "b");
    private static final Instant TIME = Instant.parse("2026-11-29T14:00:00Z");

    @BeforeEach
    void setUp() {
        repository = mock(FriendshipRepository.class);
        users = mock(UserRepository.class);
        mongo = mock(MongoTemplate.class);
        messaging = mock(SimpMessagingTemplate.class);
        presence = mock(UserPresenceService.class);
        // service = new FriendshipService(repository, users, mongo, messaging,
        // presence);
        blockRepository = mock(BlockRepository.class);

        service = new FriendshipService(
                repository,
                users,
                mongo,
                messaging,
                presence,
                blockRepository);
        a = user("a", A);
        b = user("b", B);
        c = user("c", C);
        for (User u : List.of(a, b, c)) {
            when(users.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
            when(users.findById(u.getId())).thenReturn(Optional.of(u));
        }
    }

    private User user(String id, String email) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setUsername(id);
        u.setLastSeen(TIME);
        return u;
    }

    private Friendship relation(FriendshipStatus status) {
        Friendship f = new Friendship("a", "b");
        f.setId(ID);
        f.setStatus(status);
        f.setCreatedAt(TIME);
        f.setUpdatedAt(TIME);
        f.setAcceptedAt(status == ACCEPTED ? TIME : null);
        return f;
    }

    private void existing(FriendshipStatus status) {
        Friendship f = relation(status);
        when(repository.findById(ID)).thenReturn(Optional.of(f));
        when(repository.findByUserPairKey(PAIR)).thenReturn(Optional.of(f));
    }

    // Mock MongoDB response, and verify the actual requested update separately.
    private void updateReturns(FriendshipStatus status) {
        when(mongo.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(Friendship.class)))
                .thenReturn(relation(status));
    }

    private void verifyUpdate(FriendshipStatus status) {
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(any(Query.class), update.capture(),
                any(FindAndModifyOptions.class), eq(Friendship.class));
        org.bson.Document fields = (org.bson.Document) update.getValue().getUpdateObject().get("$set");
        assertEquals(status, fields.get("status"));
        assertNotNull(fields.get("updatedAt"));
        if (status == ACCEPTED)
            assertNotNull(fields.get("acceptedAt"));
        else {
            assertTrue(fields.containsKey("acceptedAt"));
            assertNull(fields.get("acceptedAt"));
        }
    }

    private void verifyEvent(String name, String actor, FriendshipStatus status) {
        ArgumentCaptor<FriendshipEvent> event = ArgumentCaptor.forClass(FriendshipEvent.class);
        verify(messaging).convertAndSendToUser(eq(A), eq("/queue/friendships"), event.capture());
        FriendshipEvent e = event.getValue();
        assertEquals(name, e.event());
        assertEquals(actor, e.actorId());
        assertEquals(ID, e.friendshipId());
        assertEquals(status, e.status());
        verify(messaging).convertAndSendToUser(eq(B), eq("/queue/friendships"), eq(e));
        verifyNoMoreInteractions(messaging);
    }

    private void noWrites() {
        verify(repository, never()).insert(any(Friendship.class));
        verifyNoInteractions(mongo, messaging);
    }

    @Test
    void sendRequest() {
        when(repository.insert(any(Friendship.class))).thenAnswer(inv -> {
            Friendship f = inv.getArgument(0);
            f.setId(ID);
            return f;
        });
        FriendshipResponse result = service.sendFriendRequest(A, "b");
        assertEquals(PENDING, result.status());
        assertEquals("a", result.requesterId());
        assertEquals("b", result.receiverId());
        verifyEvent("FRIEND_REQUEST_SENT", "a", PENDING);
    }

    @Test
    void cannotSendToSelf() {
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, "a"));
        noWrites();
    }

    @Test
    void cannotSendToMissingUser() {
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, "missing"));
        noWrites();
    }

    @Test
    void cannotSendBlankId() {
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, " "));
        noWrites();
    }

    @Test
    void cannotSendDuplicate() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, "b"));
        noWrites();
    }

    @Test
    void cannotSendReversePending() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(B, "a"));
        noWrites();
    }

    @Test
    void cannotSendWhenFriends() {
        existing(ACCEPTED);
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, "b"));
        noWrites();
    }

    @Test
    void duplicateKeyHandled() {
        when(repository.insert(any(Friendship.class))).thenThrow(new DuplicateKeyException("duplicate"));
        assertThrows(IllegalArgumentException.class, () -> service.sendFriendRequest(A, "b"));
        verifyNoInteractions(mongo, messaging);
    }

    @Test
    void resendAfterRejected() {
        resend(REJECTED);
    }

    @Test
    void resendAfterCancelled() {
        resend(CANCELLED);
    }

    @Test
    void resendAfterUnfriended() {
        resend(UNFRIENDED);
    }

    private void resend(FriendshipStatus old) {
        existing(old);
        updateReturns(PENDING);
        assertEquals(PENDING, service.sendFriendRequest(A, "b").status());
        verifyUpdate(PENDING);
        verifyEvent("FRIEND_REQUEST_SENT", "a", PENDING);
        verify(repository, never()).insert(any(Friendship.class));
    }

    @Test
    void acceptRequest() {
        existing(PENDING);
        updateReturns(ACCEPTED);
        assertEquals(ACCEPTED, service.acceptFriendRequest(B, ID).status());
        verifyUpdate(ACCEPTED);
        verifyEvent("FRIEND_REQUEST_ACCEPTED", "b", ACCEPTED);
    }

    @Test
    void rejectRequest() {
        existing(PENDING);
        updateReturns(REJECTED);
        assertEquals(REJECTED, service.rejectFriendRequest(B, ID).status());
        verifyUpdate(REJECTED);
        verifyEvent("FRIEND_REQUEST_REJECTED", "b", REJECTED);
    }

    @Test
    void cancelRequest() {
        existing(PENDING);
        updateReturns(CANCELLED);
        assertEquals(CANCELLED, service.cancelFriendRequest(A, ID).status());
        verifyUpdate(CANCELLED);
        verifyEvent("FRIEND_REQUEST_CANCELLED", "a", CANCELLED);
    }

    @Test
    void requesterCannotAccept() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.acceptFriendRequest(A, ID));
        noWrites();
    }

    @Test
    void requesterCannotReject() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.rejectFriendRequest(A, ID));
        noWrites();
    }

    @Test
    void receiverCannotCancel() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.cancelFriendRequest(B, ID));
        noWrites();
    }

    @Test
    void outsiderCannotChangeRequest() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.acceptFriendRequest(C, ID));
        assertThrows(IllegalArgumentException.class, () -> service.rejectFriendRequest(C, ID));
        assertThrows(IllegalArgumentException.class, () -> service.cancelFriendRequest(C, ID));
        noWrites();
    }

    @Test
    void cannotAcceptNonPending() {
        existing(ACCEPTED);
        assertThrows(IllegalArgumentException.class, () -> service.acceptFriendRequest(B, ID));
        noWrites();
    }

    @Test
    void missingRequest() {
        assertThrows(IllegalArgumentException.class, () -> service.acceptFriendRequest(B, "missing"));
        noWrites();
    }

    @Test
    void concurrentUpdateFailureDoesNotPublish() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.acceptFriendRequest(B, ID));
        verifyUpdate(ACCEPTED);
        verifyNoInteractions(messaging);
    }

    @Test
    void unfriend() {
        existing(ACCEPTED);
        updateReturns(UNFRIENDED);
        assertEquals(UNFRIENDED, service.unfriend(B, "a").status());
        verifyUpdate(UNFRIENDED);
        verifyEvent("FRIEND_REMOVED", "b", UNFRIENDED);
    }

    @Test
    void cannotUnfriendPending() {
        existing(PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.unfriend(A, "b"));
        noWrites();
    }

    @Test
    void incomingRequests() {
        when(repository.findByReceiverIdAndStatusOrderByUpdatedAtDesc("b", PENDING))
                .thenReturn(List.of(relation(PENDING)));
        when(users.findAllById(any())).thenReturn(List.of(a, b));
        assertEquals("a", service.getIncomingRequests(B).get(0).requesterId());
    }

    @Test
    void outgoingRequests() {
        when(repository.findByRequesterIdAndStatusOrderByUpdatedAtDesc("a", PENDING))
                .thenReturn(List.of(relation(PENDING)));
        when(users.findAllById(any())).thenReturn(List.of(a, b));
        assertEquals("b", service.getOutgoingRequests(A).get(0).receiverId());
    }

    private void checkFriends(boolean online) {
        when(repository.findFriendsByUserId("a")).thenReturn(List.of(relation(ACCEPTED)));
        when(users.findAllById(any())).thenReturn(List.of(b));
        when(presence.isOnline("b")).thenReturn(online);
        List<FriendResponse> result = service.getFriends(A);
        assertEquals(1, result.size());
        FriendResponse f = result.get(0);
        assertEquals("b", f.userId());
        assertEquals(online, f.online());
        assertEquals(TIME, f.lastSeen());
        assertEquals(TIME, f.friendsSince());
        verify(presence).isOnline("b");
    }

    @Test
    void onlineFriend() {
        checkFriends(true);
    }

    @Test
    void offlineFriend() {
        checkFriends(false);
    }

    @Test
    void emptyFriends() {
        assertTrue(service.getFriends(A).isEmpty());
    }

    @Test
    void countFriends() {
        when(repository.countFriendsByUserId("a")).thenReturn(2L);
        assertEquals(2L, service.countFriends(A));
    }

    @Test
    void areFriendsAccepted() {
        existing(ACCEPTED);
        assertTrue(service.areFriends("a", "b"));
    }

    @Test
    void areFriendsPending() {
        existing(PENDING);
        assertFalse(service.areFriends("a", "b"));
    }

    @Test
    void relationshipPending() {
        existing(PENDING);
        assertEquals("REQUEST_SENT", service.getFriendshipStatus(A, "b").get("status"));
        assertEquals("REQUEST_RECEIVED", service.getFriendshipStatus(B, "a").get("status"));
    }

    @Test
    void relationshipAccepted() {
        existing(ACCEPTED);
        assertEquals("FRIENDS", service.getFriendshipStatus(A, "b").get("status"));
        assertEquals(false, service.getFriendshipStatus(A, "b").get("canSendRequest"));
    }

    @Test
    void relationshipNone() {
        assertEquals("NONE", service.getFriendshipStatus(A, "b").get("status"));
        assertEquals(true, service.getFriendshipStatus(A, "b").get("canSendRequest"));
    }

    @Test
    void relationshipSelf() {
        assertEquals("SELF", service.getFriendshipStatus(A, "a").get("status"));
    }
}

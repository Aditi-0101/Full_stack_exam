package com.syncroom.controller;

import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.dto.playback.ClockSyncPingRequest;
import com.syncroom.dto.playback.ClockSyncPongResponse;
import com.syncroom.dto.playback.PlaybackCommandRequest;
import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.room.RoomSnapshotDto;
import com.syncroom.dto.vote.SkipVoteRequest;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.*;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Controller;
import java.security.Principal;
import java.util.Map;

@Controller
public class WsRoomController {

    private final PlaybackSyncService playbackSyncService;
    private final QueueService queueService;
    private final VoteService voteService;
    private final ClockSyncService clockSyncService;
    private final PresenceService presenceService;
    private final RoomService roomService;
    private final SimpMessagingTemplate messagingTemplate;

    public WsRoomController(
        PlaybackSyncService playbackSyncService,
        QueueService queueService,
        VoteService voteService,
        ClockSyncService clockSyncService,
        PresenceService presenceService,
        RoomService roomService,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.playbackSyncService = playbackSyncService;
        this.queueService = queueService;
        this.voteService = voteService;
        this.clockSyncService = clockSyncService;
        this.presenceService = presenceService;
        this.roomService = roomService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/rooms/{id}/playback")
    public void handlePlayback(
        @DestinationVariable Long id,
        @Payload PlaybackCommandRequest request,
        Principal principal
    ) {
        UserPrincipal user = requirePrincipal(principal);
        playbackSyncService.executeCommand(id, user.getId(), request);
    }

    @MessageMapping("/rooms/{id}/queue")
    public void handleQueue(
        @DestinationVariable Long id,
        @Payload AddQueueItemRequest request,
        Principal principal
    ) {
        UserPrincipal user = requirePrincipal(principal);
        queueService.addTrack(id, user.getId(), request);
    }

    @MessageMapping("/rooms/{id}/vote")
    public void handleVote(
        @DestinationVariable Long id,
        @Payload(required = false) SkipVoteRequest request,
        Principal principal
    ) {
        UserPrincipal user = requirePrincipal(principal);
        voteService.voteSkip(id, user.getId(), request);
    }

    @MessageMapping("/rooms/{id}/clock-sync")
    public void handleClockSync(
        @DestinationVariable Long id,
        @Payload ClockSyncPingRequest request,
        Principal principal
    ) {
        UserPrincipal user = requirePrincipal(principal);
        ClockSyncPongResponse pong = clockSyncService.processPing(request);
        messagingTemplate.convertAndSendToUser(user.getUsername(), "/queue/clock-sync", pong);
    }

    @MessageMapping("/rooms/{id}/presence")
    public void handlePresence(
        @DestinationVariable Long id,
        @Payload(required = false) Map<String, Object> payload,
        Principal principal
    ) {
        UserPrincipal user = requirePrincipal(principal);
        presenceService.markConnectionStatus(id, user.getId(), ConnectionStatus.ONLINE);
        if (payload != null && Boolean.TRUE.equals(payload.get("requestSnapshot"))) {
            RoomSnapshotDto snapshot = roomService.getRoomSnapshot(id, user.getId());
            messagingTemplate.convertAndSendToUser(user.getUsername(), "/queue/snapshot", snapshot);
        }
    }

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public Map<String, Object> handleWsException(Exception ex) {
        return Map.of("error", ex.getClass().getSimpleName(), "message", ex.getMessage() != null ? ex.getMessage() : "WebSocket error");
    }

    private UserPrincipal requirePrincipal(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth
            && auth.getPrincipal() instanceof UserPrincipal user) {
            return user;
        }
        throw new IllegalStateException("Unauthenticated STOMP message");
    }
}

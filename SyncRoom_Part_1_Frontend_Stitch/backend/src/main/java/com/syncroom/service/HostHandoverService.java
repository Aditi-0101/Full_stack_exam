package com.syncroom.service;

import com.syncroom.domain.entity.Member;
import com.syncroom.domain.entity.Room;
import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomRole;
import com.syncroom.domain.enums.RoomStatus;
import com.syncroom.dto.host.HostChangedEventDto;
import com.syncroom.dto.presence.PresenceEventDto;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.MemberRepository;
import com.syncroom.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Service
public class HostHandoverService {

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final RoomAuthorizationService authService;
    private final PlaybackSyncService playbackSyncService;
    private final AfterCommitBroadcaster broadcaster;
    private final TaskScheduler taskScheduler;
    private final TransactionTemplate transactionTemplate;
    private final long graceSeconds;

    private final Map<Long, ScheduledFuture<?>> pendingHandovers = new ConcurrentHashMap<>();

    public HostHandoverService(
        RoomRepository roomRepository,
        MemberRepository memberRepository,
        RoomAuthorizationService authService,
        PlaybackSyncService playbackSyncService,
        AfterCommitBroadcaster broadcaster,
        @Qualifier("syncroomTaskScheduler") TaskScheduler taskScheduler,
        PlatformTransactionManager transactionManager,
        @Value("${app.room.host-disconnect-grace-seconds:30}") long graceSeconds
    ) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.authService = authService;
        this.playbackSyncService = playbackSyncService;
        this.broadcaster = broadcaster;
        this.taskScheduler = taskScheduler;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.graceSeconds = graceSeconds;
    }

    @Transactional
    public HostChangedEventDto transferHost(Long roomId, Long currentHostId, Long targetUserId) {
        Room room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        if (room.getStatus() != RoomStatus.ACTIVE) {
            throw new BadRequestException("Room is closed");
        }

        Member currentHostMember = authService.requireHost(room, currentHostId);
        if (currentHostId.equals(targetUserId)) {
            throw new BadRequestException("Target user is already the host");
        }

        Member targetMember = memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
            .orElseThrow(() -> new BadRequestException("Target user is not an active member of this room"));

        cancelPendingHandover(roomId);

        currentHostMember.setRole(RoomRole.DJ);
        targetMember.setRole(RoomRole.HOST);
        room.setHost(targetMember.getUser());

        memberRepository.save(currentHostMember);
        memberRepository.save(targetMember);
        roomRepository.save(room);

        HostChangedEventDto event = new HostChangedEventDto(
            roomId,
            currentHostMember.getUser().getId(),
            currentHostMember.getUser().getUsername(),
            targetMember.getUser().getId(),
            targetMember.getUser().getUsername(),
            "VOLUNTARY_TRANSFER",
            System.currentTimeMillis()
        );
        broadcastHostChange(roomId, event, currentHostMember, targetMember);
        return event;
    }

    @Transactional
    public void reassignHostOnLeave(Long roomId, Long leavingHostId, String reason) {
        Room room = roomRepository.findByIdForUpdate(roomId).orElse(null);
        if (room == null || room.getStatus() != RoomStatus.ACTIVE) {
            return;
        }
        if (!room.getHost().getId().equals(leavingHostId)) {
            return;
        }
        cancelPendingHandover(roomId);

        List<Member> candidates = memberRepository.findActiveByRoomIdWithUser(roomId).stream()
            .filter(m -> !m.getUser().getId().equals(leavingHostId))
            .sorted(Comparator
                .comparing((Member m) -> m.getConnectionStatus() == ConnectionStatus.ONLINE ? 0 : 1)
                .thenComparing(m -> m.getRole() == RoomRole.DJ ? 0 : 1)
                .thenComparing(Member::getJoinedAt))
            .toList();

        if (candidates.isEmpty()) {
            room.setStatus(RoomStatus.CLOSED);
            roomRepository.save(room);
            playbackSyncService.cancelAutoAdvance(roomId);
            return;
        }

        Member oldHostMember = memberRepository.findByRoomIdAndUserId(roomId, leavingHostId).orElse(null);
        if (oldHostMember != null && oldHostMember.getRole() == RoomRole.HOST) {
            oldHostMember.setRole(RoomRole.LISTENER);
            memberRepository.save(oldHostMember);
        }

        Member successor = candidates.get(0);
        successor.setRole(RoomRole.HOST);
        memberRepository.save(successor);
        room.setHost(successor.getUser());
        roomRepository.save(room);

        HostChangedEventDto event = new HostChangedEventDto(
            roomId,
            leavingHostId,
            oldHostMember != null ? oldHostMember.getUser().getUsername() : "previous-host",
            successor.getUser().getId(),
            successor.getUser().getUsername(),
            reason,
            System.currentTimeMillis()
        );
        broadcastHostChange(roomId, event, oldHostMember, successor);
    }

    public void scheduleGracefulHandoverIfHost(Long roomId, Long userId) {
        Optional<Room> roomOpt = roomRepository.findById(roomId);
        if (roomOpt.isEmpty() || roomOpt.get().getStatus() != RoomStatus.ACTIVE) return;
        if (!roomOpt.get().getHost().getId().equals(userId)) return;

        cancelPendingHandover(roomId);
        ScheduledFuture<?> future = taskScheduler.schedule(() -> transactionTemplate.executeWithoutResult(status -> {
            Optional<Member> hostMember = memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, userId);
            if (hostMember.isPresent() && hostMember.get().getConnectionStatus() != ConnectionStatus.ONLINE) {
                reassignHostOnLeave(roomId, userId, "HOST_DISCONNECTED_TIMEOUT");
            }
        }), Instant.now().plusSeconds(graceSeconds));
        pendingHandovers.put(roomId, future);
    }

    public void cancelPendingHandover(Long roomId) {
        ScheduledFuture<?> existing = pendingHandovers.remove(roomId);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    private void broadcastHostChange(Long roomId, HostChangedEventDto event, Member previousHost, Member newHost) {
        long count = memberRepository.countByRoomIdAndActiveTrue(roomId);
        long now = System.currentTimeMillis();
        broadcaster.send("/topic/rooms/" + roomId, event);
        if (previousHost != null && previousHost.isActive()) {
            PresenceEventDto prevPresence = new PresenceEventDto(
                roomId,
                previousHost.getUser().getId(),
                previousHost.getUser().getUsername(),
                previousHost.getUser().getDisplayName(),
                previousHost.getRole(),
                previousHost.getConnectionStatus(),
                "ROLE_CHANGED",
                count,
                now
            );
            broadcaster.send("/topic/rooms/" + roomId + "/presence", prevPresence);
        }
        PresenceEventDto newPresence = new PresenceEventDto(
            roomId,
            newHost.getUser().getId(),
            newHost.getUser().getUsername(),
            newHost.getUser().getDisplayName(),
            newHost.getRole(),
            newHost.getConnectionStatus(),
            "ROLE_CHANGED",
            count,
            now
        );
        broadcaster.send("/topic/rooms/" + roomId + "/presence", newPresence);
    }
}

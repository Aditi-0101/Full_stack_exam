package com.syncroom.service;

import com.syncroom.domain.entity.PlaybackState;
import com.syncroom.domain.entity.QueueItem;
import com.syncroom.domain.entity.Room;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlaybackEventType;
import com.syncroom.domain.enums.PlaybackStatus;
import com.syncroom.domain.enums.QueueItemStatus;
import com.syncroom.domain.enums.RoomStatus;
import com.syncroom.dto.playback.PlaybackCommandRequest;
import com.syncroom.dto.playback.PlaybackEventDto;
import com.syncroom.dto.queue.QueueItemDto;
import com.syncroom.dto.vote.VoteStatusDto;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.MemberRepository;
import com.syncroom.repository.PlaybackStateRepository;
import com.syncroom.repository.QueueItemRepository;
import com.syncroom.repository.RoomRepository;
import com.syncroom.domain.enums.ConnectionStatus;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Service
public class PlaybackSyncService {

    private final PlaybackStateRepository playbackStateRepository;
    private final QueueItemRepository queueItemRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final RoomAuthorizationService authService;
    private final DtoMapper dtoMapper;
    private final AfterCommitBroadcaster broadcaster;
    private final TaskScheduler taskScheduler;
    private final TransactionTemplate transactionTemplate;

    private final Map<Long, ScheduledFuture<?>> scheduledAdvances = new ConcurrentHashMap<>();

    public PlaybackSyncService(
        PlaybackStateRepository playbackStateRepository,
        QueueItemRepository queueItemRepository,
        RoomRepository roomRepository,
        MemberRepository memberRepository,
        RoomAuthorizationService authService,
        DtoMapper dtoMapper,
        AfterCommitBroadcaster broadcaster,
        @Qualifier("syncroomTaskScheduler") TaskScheduler taskScheduler,
        PlatformTransactionManager transactionManager
    ) {
        this.playbackStateRepository = playbackStateRepository;
        this.queueItemRepository = queueItemRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.authService = authService;
        this.dtoMapper = dtoMapper;
        this.broadcaster = broadcaster;
        this.taskScheduler = taskScheduler;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public PlaybackEventDto getCurrentPlayback(Long roomId, Long userId) {
        Room room = authService.requireActiveRoom(roomId);
        if (!authService.isPlatformAdmin(userId)) {
            authService.requireActiveMember(room.getId(), userId);
        }
        PlaybackState ps = playbackStateRepository.findByRoomIdWithTrack(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found for room " + roomId));
        return dtoMapper.toPlaybackEventDto(ps, PlaybackEventType.PLAYBACK_SYNC);
    }

    @Transactional
    public PlaybackEventDto executeCommand(Long roomId, Long userId, PlaybackCommandRequest req) {
        Room room = authService.requireActiveRoom(roomId);
        String action = req.action().trim().toUpperCase();

        if ("SYNC_REQUEST".equals(action)) {
            authService.requireActiveMember(roomId, userId);
            PlaybackState ps = playbackStateRepository.findByRoomIdWithTrack(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Playback state missing"));
            return dtoMapper.toPlaybackEventDto(ps, PlaybackEventType.PLAYBACK_SYNC);
        }

        authService.requirePlaybackPermission(room, userId);
        User actor = authService.requireUser(userId);
        PlaybackState ps = playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found for room " + roomId));

        long now = System.currentTimeMillis();

        return switch (action) {
            case "PLAY" -> handlePlay(room, ps, actor, req, now);
            case "PAUSE" -> handlePause(room, ps, actor, now);
            case "SEEK" -> handleSeek(room, ps, actor, req, now);
            case "SKIP" -> advanceToNextTrackLocked(room, ps, actor, true, now);
            default -> throw new BadRequestException("Unsupported playback action: " + req.action());
        };
    }

    @Transactional
    public PlaybackEventDto startQueueItemIfRequested(Long roomId, QueueItem item, User actor) {
        Room room = authService.requireActiveRoom(roomId);
        PlaybackState ps = playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));
        long now = System.currentTimeMillis();

        if (ps.getCurrentQueueItem() != null && !ps.getCurrentQueueItem().getId().equals(item.getId())) {
            QueueItem prev = ps.getCurrentQueueItem();
            if (prev.getStatus() == QueueItemStatus.PLAYING) {
                prev.setStatus(QueueItemStatus.PLAYED);
                queueItemRepository.save(prev);
            }
        }

        item.setStatus(QueueItemStatus.PLAYING);
        queueItemRepository.save(item);

        ps.setCurrentQueueItem(item);
        ps.setCurrentTrack(item.getTrack());
        ps.setStatus(PlaybackStatus.PLAYING);
        ps.setPositionMs(0L);
        ps.setServerTimestamp(now);
        ps.setSequenceNumber(ps.getSequenceNumber() + 1);
        ps.setVotingRound(ps.getVotingRound() + 1);
        ps.setUpdatedBy(actor);
        PlaybackState saved = playbackStateRepository.save(ps);

        scheduleAutoAdvance(roomId, saved.getSequenceNumber(), item.getTrack().getId(), item.getTrack().getDuration());
        PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.TRACK_CHANGED);
        broadcastPlaybackAndResetVotes(room, saved, event);
        return event;
    }

    @Transactional
    public PlaybackEventDto advanceToNextTrack(Long roomId, Long actorUserId, boolean skipped) {
        Room room = authService.requireActiveRoom(roomId);
        User actor = actorUserId != null ? authService.requireUser(actorUserId) : room.getHost();
        PlaybackState ps = playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));
        return advanceToNextTrackLocked(room, ps, actor, skipped, System.currentTimeMillis());
    }

    public PlaybackEventDto advanceToNextTrackLocked(
        Room room,
        PlaybackState ps,
        User actor,
        boolean skipped,
        long now
    ) {
        cancelAutoAdvance(room.getId());

        QueueItem currentItem = ps.getCurrentQueueItem();
        if (currentItem != null && currentItem.getStatus() == QueueItemStatus.PLAYING) {
            currentItem.setStatus(skipped ? QueueItemStatus.SKIPPED : QueueItemStatus.PLAYED);
            queueItemRepository.save(currentItem);
        }

        Optional<QueueItem> nextOpt = queueItemRepository
            .findFirstByRoomIdAndStatusOrderByPositionAscIdAsc(room.getId(), QueueItemStatus.QUEUED);

        ps.setSequenceNumber(ps.getSequenceNumber() + 1);
        ps.setVotingRound(ps.getVotingRound() + 1);
        ps.setUpdatedBy(actor);
        ps.setServerTimestamp(now);
        ps.setPositionMs(0L);

        if (nextOpt.isPresent()) {
            QueueItem next = nextOpt.get();
            next.setStatus(QueueItemStatus.PLAYING);
            queueItemRepository.save(next);
            ps.setCurrentQueueItem(next);
            ps.setCurrentTrack(next.getTrack());
            ps.setStatus(PlaybackStatus.PLAYING);
            PlaybackState saved = playbackStateRepository.save(ps);
            scheduleAutoAdvance(room.getId(), saved.getSequenceNumber(), next.getTrack().getId(), next.getTrack().getDuration());
            PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.TRACK_CHANGED);
            broadcastPlaybackAndResetVotes(room, saved, event);
            broadcastQueueSnapshot(room.getId());
            return event;
        } else {
            ps.setCurrentQueueItem(null);
            ps.setCurrentTrack(null);
            ps.setStatus(PlaybackStatus.STOPPED);
            PlaybackState saved = playbackStateRepository.save(ps);
            PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.TRACK_CHANGED);
            broadcastPlaybackAndResetVotes(room, saved, event);
            broadcastQueueSnapshot(room.getId());
            return event;
        }
    }

    private PlaybackEventDto handlePlay(Room room, PlaybackState ps, User actor, PlaybackCommandRequest req, long now) {
        if (req.queueItemId() != null) {
            QueueItem requested = queueItemRepository.findByIdAndRoomId(req.queueItemId(), room.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Queue item not found"));
            if (requested.getStatus() == QueueItemStatus.REMOVED) {
                throw new BadRequestException("Cannot play a removed queue item");
            }
            return startQueueItemIfRequested(room.getId(), requested, actor);
        }

        if (ps.getCurrentTrack() == null) {
            Optional<QueueItem> firstQueued = queueItemRepository
                .findFirstByRoomIdAndStatusOrderByPositionAscIdAsc(room.getId(), QueueItemStatus.QUEUED);
            if (firstQueued.isEmpty()) {
                throw new BadRequestException("Queue is empty. Add a track before playing.");
            }
            return startQueueItemIfRequested(room.getId(), firstQueued.get(), actor);
        }

        long pos = ps.getPositionMs();
        if (ps.getStatus() == PlaybackStatus.PLAYING) {
            pos = computeCurrentPositionMs(ps, now);
        }
        if (req.positionMs() != null) {
            pos = clampPosition(req.positionMs(), ps.getCurrentTrack().getDuration());
        }

        ps.setStatus(PlaybackStatus.PLAYING);
        ps.setPositionMs(pos);
        ps.setServerTimestamp(now);
        ps.setSequenceNumber(ps.getSequenceNumber() + 1);
        ps.setUpdatedBy(actor);
        PlaybackState saved = playbackStateRepository.save(ps);

        long remaining = Math.max(250L, saved.getCurrentTrack().getDuration() - pos);
        scheduleAutoAdvance(room.getId(), saved.getSequenceNumber(), saved.getCurrentTrack().getId(), remaining);

        PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.PLAY);
        broadcastPlayback(room.getId(), event);
        return event;
    }

    private PlaybackEventDto handlePause(Room room, PlaybackState ps, User actor, long now) {
        if (ps.getCurrentTrack() == null) {
            throw new BadRequestException("No active track to pause");
        }
        cancelAutoAdvance(room.getId());
        long pos = ps.getStatus() == PlaybackStatus.PLAYING
            ? computeCurrentPositionMs(ps, now)
            : ps.getPositionMs();

        ps.setStatus(PlaybackStatus.PAUSED);
        ps.setPositionMs(pos);
        ps.setServerTimestamp(now);
        ps.setSequenceNumber(ps.getSequenceNumber() + 1);
        ps.setUpdatedBy(actor);
        PlaybackState saved = playbackStateRepository.save(ps);

        PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.PAUSE);
        broadcastPlayback(room.getId(), event);
        return event;
    }

    private PlaybackEventDto handleSeek(Room room, PlaybackState ps, User actor, PlaybackCommandRequest req, long now) {
        if (ps.getCurrentTrack() == null) {
            throw new BadRequestException("No active track to seek");
        }
        if (req.positionMs() == null) {
            throw new BadRequestException("positionMs is required for SEEK");
        }
        long clamped = clampPosition(req.positionMs(), ps.getCurrentTrack().getDuration());
        ps.setPositionMs(clamped);
        ps.setServerTimestamp(now);
        ps.setSequenceNumber(ps.getSequenceNumber() + 1);
        ps.setUpdatedBy(actor);
        PlaybackState saved = playbackStateRepository.save(ps);

        if (saved.getStatus() == PlaybackStatus.PLAYING) {
            long remaining = Math.max(250L, saved.getCurrentTrack().getDuration() - clamped);
            scheduleAutoAdvance(room.getId(), saved.getSequenceNumber(), saved.getCurrentTrack().getId(), remaining);
        }

        PlaybackEventDto event = dtoMapper.toPlaybackEventDto(saved, PlaybackEventType.SEEK);
        broadcastPlayback(room.getId(), event);
        return event;
    }

    public long computeCurrentPositionMs(PlaybackState ps, long now) {
        if (ps.getCurrentTrack() == null) return 0L;
        if (ps.getStatus() != PlaybackStatus.PLAYING) return ps.getPositionMs();
        long elapsed = Math.max(0L, now - ps.getServerTimestamp());
        return clampPosition(ps.getPositionMs() + elapsed, ps.getCurrentTrack().getDuration());
    }

    private long clampPosition(long pos, long duration) {
        if (pos < 0) return 0L;
        return Math.min(pos, Math.max(0L, duration));
    }

    public void scheduleAutoAdvance(Long roomId, long expectedSequence, long expectedTrackId, long delayMs) {
        cancelAutoAdvance(roomId);
        Instant triggerAt = Instant.now().plusMillis(Math.max(250L, delayMs + 200L));
        ScheduledFuture<?> future = taskScheduler.schedule(
            () -> executeAutoAdvanceIfCurrent(roomId, expectedSequence, expectedTrackId),
            triggerAt
        );
        scheduledAdvances.put(roomId, future);
    }

    public void cancelAutoAdvance(Long roomId) {
        ScheduledFuture<?> existing = scheduledAdvances.remove(roomId);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    void executeAutoAdvanceIfCurrent(Long roomId, long expectedSequence, long expectedTrackId) {
        transactionTemplate.executeWithoutResult(status -> {
            Optional<Room> roomOpt = roomRepository.findById(roomId);
            if (roomOpt.isEmpty() || roomOpt.get().getStatus() != RoomStatus.ACTIVE) {
                return;
            }
            Optional<PlaybackState> psOpt = playbackStateRepository.findByRoomIdForUpdate(roomId);
            if (psOpt.isEmpty()) {
                return;
            }
            PlaybackState ps = psOpt.get();
            if (ps.getSequenceNumber() != expectedSequence
                || ps.getStatus() != PlaybackStatus.PLAYING
                || ps.getCurrentTrack() == null
                || !ps.getCurrentTrack().getId().equals(expectedTrackId)) {
                return;
            }
            advanceToNextTrackLocked(roomOpt.get(), ps, roomOpt.get().getHost(), false, System.currentTimeMillis());
        });
    }

    private void broadcastPlayback(Long roomId, PlaybackEventDto event) {
        broadcaster.send("/topic/rooms/" + roomId + "/playback", event);
        broadcaster.send("/topic/rooms/" + roomId, event);
    }

    private void broadcastPlaybackAndResetVotes(Room room, PlaybackState saved, PlaybackEventDto event) {
        broadcastPlayback(room.getId(), event);
        long onlineCount = memberRepository.countByRoomIdAndActiveTrueAndConnectionStatus(room.getId(), ConnectionStatus.ONLINE);
        long totalActive = memberRepository.countByRoomIdAndActiveTrue(room.getId());
        long eligible = Math.max(1L, onlineCount > 0 ? onlineCount : totalActive);
        long required = Math.max(1L, (long) Math.ceil(eligible * (room.getSkipThresholdPercent() / 100.0)));
        VoteStatusDto resetVote = new VoteStatusDto(
            room.getId(),
            saved.getCurrentTrack() != null ? saved.getCurrentTrack().getId() : null,
            saved.getVotingRound(),
            0L,
            required,
            eligible,
            room.getSkipThresholdPercent(),
            false,
            false
        );
        broadcaster.send("/topic/rooms/" + room.getId() + "/votes", resetVote);
    }

    private void broadcastQueueSnapshot(Long roomId) {
        List<QueueItemDto> queue = queueItemRepository
            .findByRoomIdAndStatusesWithDetails(
                roomId,
                List.of(QueueItemStatus.PLAYING, QueueItemStatus.QUEUED, QueueItemStatus.PLAYED, QueueItemStatus.SKIPPED)
            )
            .stream()
            .map(dtoMapper::toQueueItemDto)
            .toList();
        broadcaster.send("/topic/rooms/" + roomId + "/queue", queue);
    }
}

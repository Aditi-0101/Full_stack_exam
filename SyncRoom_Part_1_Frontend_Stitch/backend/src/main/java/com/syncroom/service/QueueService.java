package com.syncroom.service;

import com.syncroom.domain.entity.*;
import com.syncroom.domain.enums.PlaybackStatus;
import com.syncroom.domain.enums.QueueItemStatus;
import com.syncroom.domain.enums.RoomRole;
import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.queue.QueueItemDto;
import com.syncroom.dto.queue.ReorderQueueRequest;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ForbiddenException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.PlaybackStateRepository;
import com.syncroom.repository.QueueItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class QueueService {

    private static final List<QueueItemStatus> VISIBLE_STATUSES = List.of(
        QueueItemStatus.PLAYING, QueueItemStatus.QUEUED, QueueItemStatus.PLAYED, QueueItemStatus.SKIPPED
    );

    private final QueueItemRepository queueItemRepository;
    private final PlaybackStateRepository playbackStateRepository;
    private final TrackService trackService;
    private final RoomAuthorizationService authService;
    private final PlaybackSyncService playbackSyncService;
    private final DtoMapper dtoMapper;
    private final AfterCommitBroadcaster broadcaster;

    public QueueService(
        QueueItemRepository queueItemRepository,
        PlaybackStateRepository playbackStateRepository,
        TrackService trackService,
        RoomAuthorizationService authService,
        PlaybackSyncService playbackSyncService,
        DtoMapper dtoMapper,
        AfterCommitBroadcaster broadcaster
    ) {
        this.queueItemRepository = queueItemRepository;
        this.playbackStateRepository = playbackStateRepository;
        this.trackService = trackService;
        this.authService = authService;
        this.playbackSyncService = playbackSyncService;
        this.dtoMapper = dtoMapper;
        this.broadcaster = broadcaster;
    }

    @Transactional(readOnly = true)
    public List<QueueItemDto> getQueue(Long roomId, Long userId) {
        authService.requireActiveRoom(roomId);
        if (!authService.isPlatformAdmin(userId)) {
            authService.requireActiveMember(roomId, userId);
        }
        return queueItemRepository.findByRoomIdAndStatusesWithDetails(roomId, VISIBLE_STATUSES)
            .stream()
            .map(dtoMapper::toQueueItemDto)
            .toList();
    }

    @Transactional
    public List<QueueItemDto> addTrack(Long roomId, Long userId, AddQueueItemRequest req) {
        Room room = authService.requireActiveRoom(roomId);
        Member member = authService.requireQueueAddPermission(room, userId);
        User actor = member.getUser();
        Track track = trackService.getTrackEntity(req.trackId());

        PlaybackState ps = playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));

        int nextPos = queueItemRepository.findMaxQueuedPosition(roomId) + 1;
        QueueItem item = new QueueItem();
        item.setRoom(room);
        item.setTrack(track);
        item.setAddedBy(actor);
        item.setPosition(nextPos);
        item.setStatus(QueueItemStatus.QUEUED);
        QueueItem saved = queueItemRepository.save(item);

        boolean shouldAutoStart = ps.getCurrentTrack() == null && ps.getStatus() == PlaybackStatus.STOPPED;
        boolean forcePlay = Boolean.TRUE.equals(req.playImmediately());
        if (forcePlay) {
            authService.requirePlaybackPermission(room, userId);
        }

        if (shouldAutoStart || forcePlay) {
            playbackSyncService.startQueueItemIfRequested(roomId, saved, actor);
        }

        List<QueueItemDto> updated = queueItemRepository.findByRoomIdAndStatusesWithDetails(roomId, VISIBLE_STATUSES)
            .stream()
            .map(dtoMapper::toQueueItemDto)
            .toList();
        broadcaster.send("/topic/rooms/" + roomId + "/queue", updated);
        return updated;
    }

    @Transactional
    public List<QueueItemDto> removeItem(Long roomId, Long userId, Long itemId) {
        Room room = authService.requireActiveRoom(roomId);
        Member member = authService.requireActiveMember(roomId, userId);

        playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));

        QueueItem item = queueItemRepository.findByIdAndRoomId(itemId, roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Queue item not found: " + itemId));

        boolean isPrivileged = member.getRole() == RoomRole.HOST || member.getRole() == RoomRole.DJ;
        boolean isOwner = item.getAddedBy().getId().equals(userId);
        if (!isPrivileged && !isOwner) {
            throw new ForbiddenException("Only the host, a DJ, or the member who added this track can remove it");
        }
        if (item.getStatus() == QueueItemStatus.PLAYING) {
            throw new BadRequestException("Cannot remove the currently playing track; skip it instead");
        }
        if (item.getStatus() != QueueItemStatus.QUEUED) {
            throw new BadRequestException("Only queued tracks can be removed");
        }

        item.setStatus(QueueItemStatus.REMOVED);
        queueItemRepository.save(item);

        renumberQueuedItems(roomId);
        List<QueueItemDto> updated = queueItemRepository.findByRoomIdAndStatusesWithDetails(roomId, VISIBLE_STATUSES)
            .stream()
            .map(dtoMapper::toQueueItemDto)
            .toList();
        broadcaster.send("/topic/rooms/" + roomId + "/queue", updated);
        return updated;
    }

    @Transactional
    public List<QueueItemDto> reorderQueue(Long roomId, Long userId, ReorderQueueRequest req) {
        Room room = authService.requireActiveRoom(roomId);
        authService.requireQueueManagePermission(room, userId);

        playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));

        List<QueueItem> queued = queueItemRepository.findByRoomIdAndStatusOrderByPosition(roomId, QueueItemStatus.QUEUED);
        if (queued.size() != req.orderedItemIds().size()) {
            throw new BadRequestException("Reorder list must include every queued track exactly once");
        }

        Map<Long, QueueItem> byId = new HashMap<>();
        for (QueueItem q : queued) {
            byId.put(q.getId(), q);
        }

        Set<Long> seen = new HashSet<>();
        int pos = 1;
        for (Long id : req.orderedItemIds()) {
            if (!seen.add(id)) {
                throw new BadRequestException("Duplicate queue item ID in reorder request: " + id);
            }
            QueueItem item = byId.get(id);
            if (item == null) {
                throw new BadRequestException("Queue item does not belong to active QUEUED list: " + id);
            }
            item.setPosition(pos++);
            queueItemRepository.save(item);
        }

        List<QueueItemDto> updated = queueItemRepository.findByRoomIdAndStatusesWithDetails(roomId, VISIBLE_STATUSES)
            .stream()
            .map(dtoMapper::toQueueItemDto)
            .toList();
        broadcaster.send("/topic/rooms/" + roomId + "/queue", updated);
        return updated;
    }

    private void renumberQueuedItems(Long roomId) {
        List<QueueItem> remaining = queueItemRepository.findByRoomIdAndStatusOrderByPosition(roomId, QueueItemStatus.QUEUED);
        int pos = 1;
        for (QueueItem q : remaining) {
            if (q.getPosition() != pos) {
                q.setPosition(pos);
                queueItemRepository.save(q);
            }
            pos++;
        }
    }
}

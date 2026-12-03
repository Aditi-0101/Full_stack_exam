package com.syncroom.dto.queue;

import com.syncroom.domain.enums.QueueItemStatus;
import com.syncroom.dto.track.TrackDto;
import java.time.Instant;

public record QueueItemDto(
    Long id,
    Long roomId,
    TrackDto track,
    Long addedByUserId,
    String addedByUsername,
    int position,
    QueueItemStatus status,
    Instant addedAt
) {}

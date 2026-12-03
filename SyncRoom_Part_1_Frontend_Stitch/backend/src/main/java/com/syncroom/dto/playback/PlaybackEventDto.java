package com.syncroom.dto.playback;

import com.syncroom.domain.enums.PlaybackEventType;
import com.syncroom.domain.enums.PlaybackStatus;
import com.syncroom.dto.track.TrackDto;

public record PlaybackEventDto(
    Long roomId,
    Long trackId,
    Long queueItemId,
    TrackDto track,
    PlaybackStatus playbackStatus,
    long positionMs,
    long serverTimestamp,
    long sequenceNumber,
    long votingRound,
    PlaybackEventType eventType,
    Long updatedByUserId,
    String updatedByUsername
) {}

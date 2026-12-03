package com.syncroom.dto.room;

import com.syncroom.domain.enums.RoomStatus;
import java.time.Instant;

public record RoomDto(
    Long id,
    String roomCode,
    String name,
    Long hostId,
    String hostUsername,
    boolean isPrivate,
    int maxMembers,
    boolean allowDjPlayback,
    boolean allowListenerAddQueue,
    int skipThresholdPercent,
    RoomStatus status,
    long memberCount,
    Instant createdAt
) {}

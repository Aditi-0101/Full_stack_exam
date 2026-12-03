package com.syncroom.dto.presence;

import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomRole;

public record PresenceEventDto(
    Long roomId,
    Long userId,
    String username,
    String displayName,
    RoomRole role,
    ConnectionStatus connectionStatus,
    String eventType,
    long memberCount,
    long serverTimestamp
) {}

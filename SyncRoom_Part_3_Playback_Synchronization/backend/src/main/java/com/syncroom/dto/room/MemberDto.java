package com.syncroom.dto.room;

import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomRole;
import java.time.Instant;

public record MemberDto(
    Long id,
    Long userId,
    String username,
    String displayName,
    RoomRole role,
    ConnectionStatus connectionStatus,
    Instant joinedAt,
    Instant lastActiveAt
) {}

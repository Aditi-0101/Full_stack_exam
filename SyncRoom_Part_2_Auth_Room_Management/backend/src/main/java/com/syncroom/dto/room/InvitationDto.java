package com.syncroom.dto.room;

import com.syncroom.domain.enums.InvitationStatus;
import java.time.Instant;

public record InvitationDto(
    Long id,
    Long roomId,
    String roomName,
    String roomCode,
    String inviteToken,
    String invitedByUsername,
    String invitedUsername,
    InvitationStatus status,
    Instant expiresAt,
    Instant createdAt
) {}

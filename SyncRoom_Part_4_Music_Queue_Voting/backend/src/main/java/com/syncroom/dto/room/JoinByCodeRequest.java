package com.syncroom.dto.room;

public record JoinByCodeRequest(
    String roomCode,
    String inviteToken
) {}

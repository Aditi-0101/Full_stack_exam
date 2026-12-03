package com.syncroom.dto.playback;

public record ClockSyncPongResponse(
    long clientSendTimeMs,
    long serverReceiveTimeMs,
    long serverSendTimeMs
) {}

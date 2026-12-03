package com.syncroom.dto.playback;

import jakarta.validation.constraints.NotNull;

public record ClockSyncPingRequest(
    @NotNull Long clientSendTimeMs
) {}

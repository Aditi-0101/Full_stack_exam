package com.syncroom.dto.playback;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record PlaybackCommandRequest(
    @NotBlank String action,
    @Min(0) Long positionMs,
    Long queueItemId,
    Long trackId
) {}

package com.syncroom.dto.room;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateRoomSettingsRequest(
    @Size(min = 2, max = 80)
    String name,
    Boolean isPrivate,
    @Min(2) @Max(100)
    Integer maxMembers,
    Boolean allowDjPlayback,
    Boolean allowListenerAddQueue,
    @Min(10) @Max(100)
    Integer skipThresholdPercent
) {}

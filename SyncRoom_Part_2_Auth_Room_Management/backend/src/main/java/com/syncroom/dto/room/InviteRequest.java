package com.syncroom.dto.room;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record InviteRequest(
    String targetUsername,
    @Min(1) @Max(168)
    Integer expiresInHours
) {}

package com.syncroom.dto.auth;

import com.syncroom.domain.enums.PlatformRole;
import java.time.Instant;

public record UserSummaryDto(
    Long id,
    String username,
    String email,
    String displayName,
    PlatformRole platformRole,
    boolean enabled,
    Instant createdAt
) {}

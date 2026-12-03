package com.syncroom.dto.admin;

import com.syncroom.domain.enums.PlatformRole;

public record AdminUserUpdateRequest(
    Boolean enabled,
    PlatformRole platformRole
) {}

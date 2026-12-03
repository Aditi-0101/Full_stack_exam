package com.syncroom.dto.room;

import com.syncroom.domain.enums.RoomRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
    @NotNull RoomRole role
) {}

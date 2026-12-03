package com.syncroom.dto.host;

import jakarta.validation.constraints.NotNull;

public record TransferHostRequest(
    @NotNull Long targetUserId
) {}

package com.syncroom.dto.queue;

import jakarta.validation.constraints.NotNull;

public record AddQueueItemRequest(
    @NotNull Long trackId,
    Boolean playImmediately
) {}

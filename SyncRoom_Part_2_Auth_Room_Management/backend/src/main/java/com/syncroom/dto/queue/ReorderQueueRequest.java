package com.syncroom.dto.queue;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record ReorderQueueRequest(
    @NotEmpty List<Long> orderedItemIds
) {}

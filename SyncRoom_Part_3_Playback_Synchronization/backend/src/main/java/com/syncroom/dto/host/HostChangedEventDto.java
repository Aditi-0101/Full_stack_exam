package com.syncroom.dto.host;

public record HostChangedEventDto(
    Long roomId,
    Long previousHostId,
    String previousHostUsername,
    Long newHostId,
    String newHostUsername,
    String reason,
    long serverTimestamp
) {}

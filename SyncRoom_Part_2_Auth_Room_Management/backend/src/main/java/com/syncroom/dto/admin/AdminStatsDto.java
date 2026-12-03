package com.syncroom.dto.admin;

public record AdminStatsDto(
    long totalUsers,
    long enabledUsers,
    long totalRooms,
    long activeRooms,
    long totalTracks,
    long onlineConnections
) {}

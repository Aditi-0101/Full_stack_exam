package com.syncroom.dto.auth;

public record AuthResponse(
    String token,
    UserSummaryDto user
) {}

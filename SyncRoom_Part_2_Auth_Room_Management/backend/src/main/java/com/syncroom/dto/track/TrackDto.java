package com.syncroom.dto.track;

import com.syncroom.domain.enums.TrackSourceType;
import java.time.Instant;

public record TrackDto(
    Long id,
    String title,
    String artist,
    String album,
    long duration,
    String artworkUrl,
    String audioSourceUrl,
    TrackSourceType sourceType,
    String uploadedByUsername,
    Instant createdAt
) {}

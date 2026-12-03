package com.syncroom.dto.track;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterTrackRequest(
    @NotBlank @Size(max = 160)
    String title,
    @NotBlank @Size(max = 120)
    String artist,
    @Size(max = 120)
    String album,
    @Min(1000)
    long duration,
    @Size(max = 500)
    String artworkUrl,
    @NotBlank @Size(max = 500)
    String audioSourceUrl
) {}

package com.syncroom.controller;

import com.syncroom.dto.playback.PlaybackCommandRequest;
import com.syncroom.dto.playback.PlaybackEventDto;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.PlaybackSyncService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rooms/{id}/playback")
public class PlaybackController {

    private final PlaybackSyncService playbackSyncService;

    public PlaybackController(PlaybackSyncService playbackSyncService) {
        this.playbackSyncService = playbackSyncService;
    }

    @GetMapping
    public ResponseEntity<PlaybackEventDto> getPlayback(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(playbackSyncService.getCurrentPlayback(id, principal.getId()));
    }

    @PostMapping
    public ResponseEntity<PlaybackEventDto> sendCommand(
        @PathVariable Long id,
        @Valid @RequestBody PlaybackCommandRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(playbackSyncService.executeCommand(id, principal.getId(), request));
    }
}

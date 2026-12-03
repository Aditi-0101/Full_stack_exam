package com.syncroom.controller;

import com.syncroom.dto.track.RegisterTrackRequest;
import com.syncroom.dto.track.TrackDto;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.TrackService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/tracks")
public class TrackController {

    private final TrackService trackService;

    public TrackController(TrackService trackService) {
        this.trackService = trackService;
    }

    @GetMapping
    public ResponseEntity<List<TrackDto>> listTracks() {
        return ResponseEntity.ok(trackService.listAllTracks());
    }

    @PostMapping
    public ResponseEntity<TrackDto> registerExternal(
        @Valid @RequestBody RegisterTrackRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(trackService.registerExternalTrack(request, principal.getId()));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TrackDto> uploadAudio(
        @RequestParam("file") MultipartFile file,
        @RequestParam("title") String title,
        @RequestParam("artist") String artist,
        @RequestParam(value = "album", required = false) String album,
        @RequestParam("duration") long duration,
        @AuthenticationPrincipal UserPrincipal principal
    ) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(trackService.uploadAudioTrack(file, title, artist, album, duration, principal.getId()));
    }
}

package com.syncroom.controller;

import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.service.DemoAudioGenerator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api/audio")
public class AudioStreamController {

    private static final long CHUNK_SIZE = 512 * 1024L;
    private final DemoAudioGenerator demoAudioGenerator;

    public AudioStreamController(DemoAudioGenerator demoAudioGenerator) {
        this.demoAudioGenerator = demoAudioGenerator;
    }

    @GetMapping("/{filename}")
    public ResponseEntity<ResourceRegion> streamAudio(
        @PathVariable String filename,
        @RequestHeader HttpHeaders headers
    ) throws IOException {
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ResourceNotFoundException("Invalid audio file path");
        }
        Path file = demoAudioGenerator.getStorageDir().resolve(filename).normalize();
        if (!file.startsWith(demoAudioGenerator.getStorageDir()) || !Files.exists(file)) {
            throw new ResourceNotFoundException("Audio file not found: " + filename);
        }

        Resource resource = new FileSystemResource(file);
        long contentLength = resource.contentLength();
        MediaType mediaType = resolveMediaType(filename);

        List<HttpRange> ranges = headers.getRange();
        ResourceRegion region;
        HttpStatus status;
        if (ranges.isEmpty()) {
            long len = Math.min(CHUNK_SIZE, contentLength);
            region = new ResourceRegion(resource, 0, contentLength <= CHUNK_SIZE ? contentLength : len);
            status = HttpStatus.OK;
        } else {
            HttpRange range = ranges.get(0);
            long start = range.getRangeStart(contentLength);
            long end = range.getRangeEnd(contentLength);
            long rangeLength = Math.min(CHUNK_SIZE, end - start + 1);
            region = new ResourceRegion(resource, start, rangeLength);
            status = HttpStatus.PARTIAL_CONTENT;
        }

        return ResponseEntity.status(status)
            .contentType(mediaType)
            .header(HttpHeaders.ACCEPT_RANGES, "bytes")
            .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
            .body(region);
    }

    private MediaType resolveMediaType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".mp3")) return MediaType.valueOf("audio/mpeg");
        if (lower.endsWith(".ogg")) return MediaType.valueOf("audio/ogg");
        if (lower.endsWith(".m4a")) return MediaType.valueOf("audio/mp4");
        if (lower.endsWith(".flac")) return MediaType.valueOf("audio/flac");
        if (lower.endsWith(".webm")) return MediaType.valueOf("audio/webm");
        return MediaType.valueOf("audio/wav");
    }
}

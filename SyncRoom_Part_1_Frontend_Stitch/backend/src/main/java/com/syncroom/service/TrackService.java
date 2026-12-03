package com.syncroom.service;

import com.syncroom.domain.entity.Track;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.TrackSourceType;
import com.syncroom.dto.track.RegisterTrackRequest;
import com.syncroom.dto.track.TrackDto;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.TrackRepository;
import com.syncroom.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class TrackService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".mp3", ".wav", ".ogg", ".m4a", ".aac", ".flac", ".webm");
    private static final Set<String> ALLOWED_MIME_PREFIXES = Set.of("audio/");

    private final TrackRepository trackRepository;
    private final UserRepository userRepository;
    private final DemoAudioGenerator demoAudioGenerator;
    private final DtoMapper dtoMapper;

    public TrackService(
        TrackRepository trackRepository,
        UserRepository userRepository,
        DemoAudioGenerator demoAudioGenerator,
        DtoMapper dtoMapper
    ) {
        this.trackRepository = trackRepository;
        this.userRepository = userRepository;
        this.demoAudioGenerator = demoAudioGenerator;
        this.dtoMapper = dtoMapper;
    }

    public List<TrackDto> listAllTracks() {
        return trackRepository.findAllByOrderByCreatedAtDesc().stream()
            .map(dtoMapper::toTrackDto)
            .toList();
    }

    public Track getTrackEntity(Long trackId) {
        return trackRepository.findById(trackId)
            .orElseThrow(() -> new ResourceNotFoundException("Track not found: " + trackId));
    }

    @Transactional
    public TrackDto registerExternalTrack(RegisterTrackRequest req, Long userId) {
        validateAudioUrl(req.audioSourceUrl());
        User uploader = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Track track = new Track();
        track.setTitle(req.title().trim());
        track.setArtist(req.artist().trim());
        track.setAlbum(req.album() != null ? req.album().trim() : "External");
        track.setDuration(req.duration());
        track.setArtworkUrl(req.artworkUrl());
        track.setAudioSourceUrl(req.audioSourceUrl().trim());
        track.setSourceType(TrackSourceType.EXTERNAL_LICENSED);
        track.setUploadedBy(uploader);

        return dtoMapper.toTrackDto(trackRepository.save(track));
    }

    @Transactional
    public TrackDto uploadAudioTrack(
        MultipartFile file,
        String title,
        String artist,
        String album,
        long durationMs,
        Long userId
    ) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Audio file is required");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("Unsupported audio format. Allowed: " + ALLOWED_EXTENSIONS);
        }
        String contentType = file.getContentType();
        if (contentType != null && ALLOWED_MIME_PREFIXES.stream().noneMatch(contentType::startsWith)
            && !"application/octet-stream".equals(contentType)) {
            throw new BadRequestException("Invalid audio content type: " + contentType);
        }
        if (durationMs < 1000) {
            throw new BadRequestException("Track duration must be at least 1000 ms");
        }

        User uploader = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Files.createDirectories(demoAudioGenerator.getStorageDir());
        String storedFilename = UUID.randomUUID() + ext;
        Path target = demoAudioGenerator.getStorageDir().resolve(storedFilename).normalize();
        if (!target.startsWith(demoAudioGenerator.getStorageDir())) {
            throw new BadRequestException("Invalid storage filename");
        }
        file.transferTo(target);

        Track track = new Track();
        track.setTitle(title.trim());
        track.setArtist(artist.trim());
        track.setAlbum(album != null && !album.isBlank() ? album.trim() : "Uploaded");
        track.setDuration(durationMs);
        track.setAudioSourceUrl("/api/audio/" + storedFilename);
        track.setSourceType(TrackSourceType.UPLOADED);
        track.setUploadedBy(uploader);

        return dtoMapper.toTrackDto(trackRepository.save(track));
    }

    private void validateAudioUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            boolean isRelativeApiAudio = rawUrl.trim().startsWith("/api/audio/");
            if (!isRelativeApiAudio && (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))) {
                throw new BadRequestException("Audio source URL must use HTTP/HTTPS or local /api/audio/ path");
            }
            String host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
            if (host.contains("youtube.com") || host.contains("youtu.be") || host.contains("open.spotify.com")) {
                throw new BadRequestException("Webpage links (YouTube/Spotify) are not direct playable audio sources");
            }
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid audio source URL");
        }
    }
}

package com.syncroom.domain.entity;

import com.syncroom.domain.enums.TrackSourceType;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tracks")
public class Track {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 120)
    private String artist;

    @Column(length = 120)
    private String album;

    @Column(name = "duration", nullable = false)
    private long duration;

    @Column(name = "artwork_url", length = 500)
    private String artworkUrl;

    @Column(name = "audio_source_url", nullable = false, length = 500)
    private String audioSourceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private TrackSourceType sourceType = TrackSourceType.DEMO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by")
    private User uploadedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getArtist() { return artist; }
    public void setArtist(String artist) { this.artist = artist; }

    public String getAlbum() { return album; }
    public void setAlbum(String album) { this.album = album; }

    public long getDuration() { return duration; }
    public void setDuration(long duration) { this.duration = duration; }

    public String getArtworkUrl() { return artworkUrl; }
    public void setArtworkUrl(String artworkUrl) { this.artworkUrl = artworkUrl; }

    public String getAudioSourceUrl() { return audioSourceUrl; }
    public void setAudioSourceUrl(String audioSourceUrl) { this.audioSourceUrl = audioSourceUrl; }

    public TrackSourceType getSourceType() { return sourceType; }
    public void setSourceType(TrackSourceType sourceType) { this.sourceType = sourceType; }

    public User getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(User uploadedBy) { this.uploadedBy = uploadedBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

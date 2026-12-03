package com.syncroom.domain.entity;

import com.syncroom.domain.enums.RoomStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_code", nullable = false, unique = true, length = 16)
    private String roomCode;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id", nullable = false)
    private User host;

    @Column(name = "is_private", nullable = false)
    private boolean isPrivate = false;

    @Column(name = "max_members", nullable = false)
    private int maxMembers = 25;

    @Column(name = "allow_dj_playback", nullable = false)
    private boolean allowDjPlayback = false;

    @Column(name = "allow_listener_add_queue", nullable = false)
    private boolean allowListenerAddQueue = true;

    @Column(name = "skip_threshold_percent", nullable = false)
    private int skipThresholdPercent = 50;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoomStatus status = RoomStatus.ACTIVE;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public User getHost() { return host; }
    public void setHost(User host) { this.host = host; }

    public boolean isPrivate() { return isPrivate; }
    public void setPrivate(boolean aPrivate) { isPrivate = aPrivate; }

    public int getMaxMembers() { return maxMembers; }
    public void setMaxMembers(int maxMembers) { this.maxMembers = maxMembers; }

    public boolean isAllowDjPlayback() { return allowDjPlayback; }
    public void setAllowDjPlayback(boolean allowDjPlayback) { this.allowDjPlayback = allowDjPlayback; }

    public boolean isAllowListenerAddQueue() { return allowListenerAddQueue; }
    public void setAllowListenerAddQueue(boolean allowListenerAddQueue) { this.allowListenerAddQueue = allowListenerAddQueue; }

    public int getSkipThresholdPercent() { return skipThresholdPercent; }
    public void setSkipThresholdPercent(int skipThresholdPercent) { this.skipThresholdPercent = skipThresholdPercent; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public RoomStatus getStatus() { return status; }
    public void setStatus(RoomStatus status) { this.status = status; }
}

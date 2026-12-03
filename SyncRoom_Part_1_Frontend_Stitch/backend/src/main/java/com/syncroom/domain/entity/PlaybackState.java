package com.syncroom.domain.entity;

import com.syncroom.domain.enums.PlaybackStatus;
import jakarta.persistence.*;

@Entity
@Table(name = "playback_states")
public class PlaybackState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false, unique = true)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_track_id")
    private Track currentTrack;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_queue_item_id")
    private QueueItem currentQueueItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlaybackStatus status = PlaybackStatus.STOPPED;

    @Column(name = "position_ms", nullable = false)
    private long positionMs = 0L;

    @Column(name = "server_timestamp", nullable = false)
    private long serverTimestamp;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber = 0L;

    @Column(name = "voting_round", nullable = false)
    private long votingRound = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Room getRoom() { return room; }
    public void setRoom(Room room) { this.room = room; }

    public Track getCurrentTrack() { return currentTrack; }
    public void setCurrentTrack(Track currentTrack) { this.currentTrack = currentTrack; }

    public QueueItem getCurrentQueueItem() { return currentQueueItem; }
    public void setCurrentQueueItem(QueueItem currentQueueItem) { this.currentQueueItem = currentQueueItem; }

    public PlaybackStatus getStatus() { return status; }
    public void setStatus(PlaybackStatus status) { this.status = status; }

    public long getPositionMs() { return positionMs; }
    public void setPositionMs(long positionMs) { this.positionMs = positionMs; }

    public long getServerTimestamp() { return serverTimestamp; }
    public void setServerTimestamp(long serverTimestamp) { this.serverTimestamp = serverTimestamp; }

    public long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(long sequenceNumber) { this.sequenceNumber = sequenceNumber; }

    public long getVotingRound() { return votingRound; }
    public void setVotingRound(long votingRound) { this.votingRound = votingRound; }

    public User getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(User updatedBy) { this.updatedBy = updatedBy; }
}

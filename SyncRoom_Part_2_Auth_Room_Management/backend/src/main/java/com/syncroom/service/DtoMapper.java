package com.syncroom.service;

import com.syncroom.domain.entity.*;
import com.syncroom.domain.enums.PlaybackEventType;
import com.syncroom.dto.auth.UserSummaryDto;
import com.syncroom.dto.playback.PlaybackEventDto;
import com.syncroom.dto.queue.QueueItemDto;
import com.syncroom.dto.room.InvitationDto;
import com.syncroom.dto.room.MemberDto;
import com.syncroom.dto.room.RoomDto;
import com.syncroom.dto.track.TrackDto;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public UserSummaryDto toUserSummary(User user) {
        return new UserSummaryDto(
            user.getId(),
            user.getUsername(),
            user.getEmail(),
            user.getDisplayName(),
            user.getPlatformRole(),
            user.isEnabled(),
            user.getCreatedAt()
        );
    }

    public RoomDto toRoomDto(Room room, long memberCount) {
        return new RoomDto(
            room.getId(),
            room.getRoomCode(),
            room.getName(),
            room.getHost().getId(),
            room.getHost().getUsername(),
            room.isPrivate(),
            room.getMaxMembers(),
            room.isAllowDjPlayback(),
            room.isAllowListenerAddQueue(),
            room.getSkipThresholdPercent(),
            room.getStatus(),
            memberCount,
            room.getCreatedAt()
        );
    }

    public MemberDto toMemberDto(Member member) {
        User u = member.getUser();
        return new MemberDto(
            member.getId(),
            u.getId(),
            u.getUsername(),
            u.getDisplayName(),
            member.getRole(),
            member.getConnectionStatus(),
            member.getJoinedAt(),
            member.getLastActiveAt()
        );
    }

    public InvitationDto toInvitationDto(RoomInvitation inv) {
        return new InvitationDto(
            inv.getId(),
            inv.getRoom().getId(),
            inv.getRoom().getName(),
            inv.getRoom().getRoomCode(),
            inv.getInviteToken(),
            inv.getInvitedBy().getUsername(),
            inv.getInvitedUser() != null ? inv.getInvitedUser().getUsername() : null,
            inv.getStatus(),
            inv.getExpiresAt(),
            inv.getCreatedAt()
        );
    }

    public TrackDto toTrackDto(Track track) {
        return new TrackDto(
            track.getId(),
            track.getTitle(),
            track.getArtist(),
            track.getAlbum(),
            track.getDuration(),
            track.getArtworkUrl(),
            track.getAudioSourceUrl(),
            track.getSourceType(),
            track.getUploadedBy() != null ? track.getUploadedBy().getUsername() : "SyncRoom Studio",
            track.getCreatedAt()
        );
    }

    public QueueItemDto toQueueItemDto(QueueItem item) {
        return new QueueItemDto(
            item.getId(),
            item.getRoom().getId(),
            toTrackDto(item.getTrack()),
            item.getAddedBy().getId(),
            item.getAddedBy().getUsername(),
            item.getPosition(),
            item.getStatus(),
            item.getAddedAt()
        );
    }

    public PlaybackEventDto toPlaybackEventDto(PlaybackState ps, PlaybackEventType eventType) {
        Track track = ps.getCurrentTrack();
        return new PlaybackEventDto(
            ps.getRoom().getId(),
            track != null ? track.getId() : null,
            ps.getCurrentQueueItem() != null ? ps.getCurrentQueueItem().getId() : null,
            track != null ? toTrackDto(track) : null,
            ps.getStatus(),
            ps.getPositionMs(),
            ps.getServerTimestamp(),
            ps.getSequenceNumber(),
            ps.getVotingRound(),
            eventType,
            ps.getUpdatedBy() != null ? ps.getUpdatedBy().getId() : null,
            ps.getUpdatedBy() != null ? ps.getUpdatedBy().getUsername() : null
        );
    }
}

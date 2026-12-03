package com.syncroom.dto.room;

import com.syncroom.dto.playback.PlaybackEventDto;
import com.syncroom.dto.queue.QueueItemDto;
import com.syncroom.dto.vote.VoteStatusDto;
import java.util.List;

public record RoomSnapshotDto(
    RoomDto room,
    List<MemberDto> members,
    PlaybackEventDto playback,
    List<QueueItemDto> queue,
    VoteStatusDto voteStatus,
    long serverTimestamp
) {}

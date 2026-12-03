package com.syncroom.service;

import com.syncroom.domain.entity.*;
import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomRole;
import com.syncroom.domain.enums.VoteType;
import com.syncroom.dto.vote.SkipVoteRequest;
import com.syncroom.dto.vote.VoteStatusDto;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ConflictException;
import com.syncroom.exception.ForbiddenException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.MemberRepository;
import com.syncroom.repository.PlaybackStateRepository;
import com.syncroom.repository.VoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoteService {

    private final VoteRepository voteRepository;
    private final PlaybackStateRepository playbackStateRepository;
    private final MemberRepository memberRepository;
    private final RoomAuthorizationService authService;
    private final PlaybackSyncService playbackSyncService;
    private final AfterCommitBroadcaster broadcaster;

    public VoteService(
        VoteRepository voteRepository,
        PlaybackStateRepository playbackStateRepository,
        MemberRepository memberRepository,
        RoomAuthorizationService authService,
        PlaybackSyncService playbackSyncService,
        AfterCommitBroadcaster broadcaster
    ) {
        this.voteRepository = voteRepository;
        this.playbackStateRepository = playbackStateRepository;
        this.memberRepository = memberRepository;
        this.authService = authService;
        this.playbackSyncService = playbackSyncService;
        this.broadcaster = broadcaster;
    }

    @Transactional(readOnly = true)
    public VoteStatusDto getVoteStatus(Long roomId, Long userId) {
        Room room = authService.requireActiveRoom(roomId);
        if (!authService.isPlatformAdmin(userId)) {
            authService.requireActiveMember(roomId, userId);
        }
        PlaybackState ps = playbackStateRepository.findByRoomIdWithTrack(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));
        return buildStatus(room, ps, userId, false);
    }

    @Transactional
    public VoteStatusDto voteSkip(Long roomId, Long userId, SkipVoteRequest req) {
        Room room = authService.requireActiveRoom(roomId);
        Member member = authService.requireActiveMember(roomId, userId);

        PlaybackState ps = playbackStateRepository.findByRoomIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Playback state not found"));

        if (ps.getCurrentTrack() == null) {
            throw new BadRequestException("No track is currently playing");
        }

        if (req != null && Boolean.TRUE.equals(req.override())) {
            if (member.getRole() != RoomRole.HOST && !(member.getRole() == RoomRole.DJ && room.isAllowDjPlayback())) {
                throw new ForbiddenException("Only the host can override skip voting");
            }
            playbackSyncService.advanceToNextTrackLocked(room, ps, member.getUser(), true, System.currentTimeMillis());
            return buildStatus(room, ps, userId, true);
        }

        Long trackId = ps.getCurrentTrack().getId();
        long round = ps.getVotingRound();

        if (voteRepository.existsByRoomIdAndTrackIdAndVotingRoundAndUserId(roomId, trackId, round, userId)) {
            throw new ConflictException("You have already voted to skip this track");
        }

        Vote vote = new Vote();
        vote.setRoom(room);
        vote.setTrack(ps.getCurrentTrack());
        vote.setUser(member.getUser());
        vote.setVotingRound(round);
        vote.setVoteType(VoteType.SKIP);
        voteRepository.saveAndFlush(vote);

        VoteStatusDto status = buildStatus(room, ps, userId, false);
        if (status.currentVotes() >= status.requiredVotes()) {
            playbackSyncService.advanceToNextTrackLocked(room, ps, member.getUser(), true, System.currentTimeMillis());
            VoteStatusDto skippedStatus = new VoteStatusDto(
                room.getId(),
                ps.getCurrentTrack() != null ? ps.getCurrentTrack().getId() : null,
                ps.getVotingRound(),
                0L,
                status.requiredVotes(),
                status.eligibleVoters(),
                room.getSkipThresholdPercent(),
                false,
                true
            );
            broadcaster.send("/topic/rooms/" + roomId + "/votes", skippedStatus);
            return skippedStatus;
        }

        broadcaster.send("/topic/rooms/" + roomId + "/votes", status);
        broadcaster.send("/topic/rooms/" + roomId, status);
        return status;
    }

    private VoteStatusDto buildStatus(Room room, PlaybackState ps, Long userId, boolean skipped) {
        Long trackId = ps.getCurrentTrack() != null ? ps.getCurrentTrack().getId() : null;
        long round = ps.getVotingRound();
        long online = memberRepository.countByRoomIdAndActiveTrueAndConnectionStatus(room.getId(), ConnectionStatus.ONLINE);
        long active = memberRepository.countByRoomIdAndActiveTrue(room.getId());
        long eligible = Math.max(1L, online > 0 ? online : active);
        long required = Math.max(1L, (long) Math.ceil(eligible * (room.getSkipThresholdPercent() / 100.0)));

        long currentVotes = trackId != null
            ? voteRepository.countByRoomIdAndTrackIdAndVotingRoundAndVoteType(room.getId(), trackId, round, VoteType.SKIP)
            : 0L;
        boolean userHasVoted = trackId != null && userId != null
            && voteRepository.existsByRoomIdAndTrackIdAndVotingRoundAndUserId(room.getId(), trackId, round, userId);

        return new VoteStatusDto(
            room.getId(),
            trackId,
            round,
            currentVotes,
            required,
            eligible,
            room.getSkipThresholdPercent(),
            userHasVoted,
            skipped
        );
    }
}

package com.syncroom.service;

import com.syncroom.domain.entity.*;
import com.syncroom.domain.enums.*;
import com.syncroom.dto.presence.PresenceEventDto;
import com.syncroom.dto.room.*;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ForbiddenException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class RoomService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final PlaybackStateRepository playbackStateRepository;
    private final RoomInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final RoomAuthorizationService authService;
    private final PlaybackSyncService playbackSyncService;
    private final QueueService queueService;
    private final VoteService voteService;
    private final HostHandoverService hostHandoverService;
    private final DtoMapper dtoMapper;
    private final AfterCommitBroadcaster broadcaster;

    public RoomService(
        RoomRepository roomRepository,
        MemberRepository memberRepository,
        PlaybackStateRepository playbackStateRepository,
        RoomInvitationRepository invitationRepository,
        UserRepository userRepository,
        RoomAuthorizationService authService,
        PlaybackSyncService playbackSyncService,
        QueueService queueService,
        VoteService voteService,
        HostHandoverService hostHandoverService,
        DtoMapper dtoMapper,
        AfterCommitBroadcaster broadcaster
    ) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.playbackStateRepository = playbackStateRepository;
        this.invitationRepository = invitationRepository;
        this.userRepository = userRepository;
        this.authService = authService;
        this.playbackSyncService = playbackSyncService;
        this.queueService = queueService;
        this.voteService = voteService;
        this.hostHandoverService = hostHandoverService;
        this.dtoMapper = dtoMapper;
        this.broadcaster = broadcaster;
    }

    @Transactional
    public RoomDto createRoom(CreateRoomRequest req, Long userId) {
        User host = authService.requireUser(userId);
        Room room = new Room();
        room.setRoomCode(generateUniqueRoomCode());
        room.setName(req.name().trim());
        room.setHost(host);
        room.setPrivate(req.isPrivate());
        room.setMaxMembers(req.maxMembers() != null ? req.maxMembers() : 25);
        room.setAllowDjPlayback(Boolean.TRUE.equals(req.allowDjPlayback()));
        room.setAllowListenerAddQueue(req.allowListenerAddQueue() == null || req.allowListenerAddQueue());
        room.setSkipThresholdPercent(req.skipThresholdPercent() != null ? req.skipThresholdPercent() : 50);
        room.setStatus(RoomStatus.ACTIVE);
        Room savedRoom = roomRepository.save(room);

        Instant now = Instant.now();
        Member hostMember = new Member();
        hostMember.setRoom(savedRoom);
        hostMember.setUser(host);
        hostMember.setRole(RoomRole.HOST);
        hostMember.setJoinedAt(now);
        hostMember.setLastActiveAt(now);
        hostMember.setConnectionStatus(ConnectionStatus.ONLINE);
        hostMember.setActive(true);
        memberRepository.save(hostMember);

        PlaybackState ps = new PlaybackState();
        ps.setRoom(savedRoom);
        ps.setStatus(PlaybackStatus.STOPPED);
        ps.setPositionMs(0L);
        ps.setServerTimestamp(System.currentTimeMillis());
        ps.setSequenceNumber(0L);
        ps.setVotingRound(1L);
        ps.setUpdatedBy(host);
        playbackStateRepository.save(ps);

        return dtoMapper.toRoomDto(savedRoom, 1L);
    }

    @Transactional(readOnly = true)
    public RoomSnapshotDto getRoomSnapshot(Long roomId, Long userId) {
        Room room = authService.requireActiveRoom(roomId);
        if (!authService.isPlatformAdmin(userId)) {
            authService.requireActiveMember(roomId, userId);
        }
        List<MemberDto> members = getMembers(roomId, userId);
        return new RoomSnapshotDto(
            dtoMapper.toRoomDto(room, members.size()),
            members,
            playbackSyncService.getCurrentPlayback(roomId, userId),
            queueService.getQueue(roomId, userId),
            voteService.getVoteStatus(roomId, userId),
            System.currentTimeMillis()
        );
    }

    @Transactional(readOnly = true)
    public List<RoomDto> listPublicRooms() {
        return roomRepository.findByStatusAndIsPrivateFalseOrderByCreatedAtDesc(RoomStatus.ACTIVE).stream()
            .map(r -> dtoMapper.toRoomDto(r, memberRepository.countByRoomIdAndActiveTrue(r.getId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RoomDto> listUserRecentRooms(Long userId) {
        return memberRepository.findUserRooms(userId, RoomStatus.ACTIVE).stream()
            .map(m -> dtoMapper.toRoomDto(m.getRoom(), memberRepository.countByRoomIdAndActiveTrue(m.getRoom().getId())))
            .toList();
    }

    @Transactional
    public RoomDto joinRoom(Long roomId, Long userId, String inviteToken) {
        Room room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        return performJoin(room, userId, inviteToken);
    }

    @Transactional
    public RoomDto joinByCodeOrToken(JoinByCodeRequest req, Long userId) {
        if (req.inviteToken() != null && !req.inviteToken().isBlank()) {
            RoomInvitation inv = invitationRepository.findByInviteTokenWithDetails(req.inviteToken().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
            Room lockedRoom = roomRepository.findByIdForUpdate(inv.getRoom().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
            return performJoin(lockedRoom, userId, req.inviteToken().trim());
        }
        if (req.roomCode() == null || req.roomCode().isBlank()) {
            throw new BadRequestException("Provide either a roomCode or inviteToken");
        }
        Room room = roomRepository.findByRoomCodeIgnoreCase(req.roomCode().trim())
            .orElseThrow(() -> new ResourceNotFoundException("No active room found with code: " + req.roomCode()));
        Room lockedRoom = roomRepository.findByIdForUpdate(room.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        return performJoin(lockedRoom, userId, null);
    }

    private RoomDto performJoin(Room room, Long userId, String inviteToken) {
        if (room.getStatus() != RoomStatus.ACTIVE) {
            throw new BadRequestException("This room has been closed");
        }
        User user = authService.requireUser(userId);
        Optional<Member> existingOpt = memberRepository.findByRoomIdAndUserId(room.getId(), userId);
        if (existingOpt.isPresent() && existingOpt.get().isActive()) {
            Member existing = existingOpt.get();
            existing.setLastActiveAt(Instant.now());
            memberRepository.save(existing);
            return dtoMapper.toRoomDto(room, memberRepository.countByRoomIdAndActiveTrue(room.getId()));
        }

        if (room.isPrivate()) {
            validatePrivateJoin(room, user, inviteToken);
        } else if (inviteToken != null && !inviteToken.isBlank()) {
            consumeValidInvitationIfPresent(room, user, inviteToken);
        }

        long currentCount = memberRepository.countByRoomIdAndActiveTrue(room.getId());
        if (currentCount >= room.getMaxMembers()) {
            throw new BadRequestException("Room is full (max " + room.getMaxMembers() + " members)");
        }

        Instant now = Instant.now();
        Member member = existingOpt.orElseGet(Member::new);
        member.setRoom(room);
        member.setUser(user);
        member.setRole(room.getHost().getId().equals(userId) ? RoomRole.HOST : RoomRole.LISTENER);
        member.setJoinedAt(now);
        member.setLastActiveAt(now);
        member.setConnectionStatus(ConnectionStatus.ONLINE);
        member.setActive(true);
        Member saved = memberRepository.save(member);

        long updatedCount = memberRepository.countByRoomIdAndActiveTrue(room.getId());
        PresenceEventDto event = new PresenceEventDto(
            room.getId(),
            user.getId(),
            user.getUsername(),
            user.getDisplayName(),
            saved.getRole(),
            saved.getConnectionStatus(),
            "JOINED",
            updatedCount,
            System.currentTimeMillis()
        );
        broadcaster.send("/topic/rooms/" + room.getId() + "/presence", event);
        broadcaster.send("/topic/rooms/" + room.getId(), event);
        return dtoMapper.toRoomDto(room, updatedCount);
    }

    private void validatePrivateJoin(Room room, User user, String inviteToken) {
        if (room.getHost().getId().equals(user.getId()) || user.getPlatformRole() == PlatformRole.ADMIN) {
            return;
        }
        if (inviteToken == null || inviteToken.isBlank()) {
            throw new ForbiddenException("This room is private. A valid invitation is required.");
        }
        consumeValidInvitationIfPresent(room, user, inviteToken);
    }

    private void consumeValidInvitationIfPresent(Room room, User user, String inviteToken) {
        RoomInvitation inv = invitationRepository.findByInviteTokenWithDetails(inviteToken.trim())
            .orElseThrow(() -> new ForbiddenException("Invalid invitation token"));
        if (!inv.getRoom().getId().equals(room.getId())) {
            throw new ForbiddenException("Invitation does not match this room");
        }
        if (inv.getStatus() != InvitationStatus.PENDING || inv.getExpiresAt().isBefore(Instant.now())) {
            throw new ForbiddenException("Invitation has expired or is no longer active");
        }
        if (inv.getInvitedUser() != null && !inv.getInvitedUser().getId().equals(user.getId())) {
            throw new ForbiddenException("This invitation is addressed to another user");
        }
        if (inv.getInvitedUser() != null) {
            inv.setStatus(InvitationStatus.ACCEPTED);
            invitationRepository.save(inv);
        }
    }

    @Transactional
    public void leaveRoom(Long roomId, Long userId) {
        Room room = authService.requireActiveRoom(roomId);
        Member member = authService.requireActiveMember(roomId, userId);

        boolean wasHost = member.getRole() == RoomRole.HOST;
        member.setActive(false);
        member.setConnectionStatus(ConnectionStatus.OFFLINE);
        member.setLastActiveAt(Instant.now());
        memberRepository.save(member);

        long remaining = memberRepository.countByRoomIdAndActiveTrue(roomId);
        PresenceEventDto event = new PresenceEventDto(
            roomId,
            member.getUser().getId(),
            member.getUser().getUsername(),
            member.getUser().getDisplayName(),
            member.getRole(),
            ConnectionStatus.OFFLINE,
            "LEFT",
            remaining,
            System.currentTimeMillis()
        );
        broadcaster.send("/topic/rooms/" + roomId + "/presence", event);
        broadcaster.send("/topic/rooms/" + roomId, event);

        if (wasHost) {
            hostHandoverService.reassignHostOnLeave(roomId, userId, "HOST_LEFT");
        }
    }

    @Transactional(readOnly = true)
    public List<MemberDto> getMembers(Long roomId, Long userId) {
        authService.requireActiveRoom(roomId);
        if (!authService.isPlatformAdmin(userId)) {
            authService.requireActiveMember(roomId, userId);
        }
        return memberRepository.findActiveByRoomIdWithUser(roomId).stream()
            .map(dtoMapper::toMemberDto)
            .toList();
    }

    @Transactional
    public InvitationDto createInvitation(Long roomId, Long inviterId, InviteRequest req) {
        Room room = authService.requireActiveRoom(roomId);
        authService.requireActiveMember(roomId, inviterId);
        User inviter = authService.requireUser(inviterId);

        User targetUser = null;
        if (req != null && req.targetUsername() != null && !req.targetUsername().isBlank()) {
            targetUser = userRepository.findByUsernameIgnoreCase(req.targetUsername().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Target user not found: " + req.targetUsername()));
        }

        int hours = (req != null && req.expiresInHours() != null) ? req.expiresInHours() : 24;
        RoomInvitation inv = new RoomInvitation();
        inv.setRoom(room);
        inv.setInviteToken(UUID.randomUUID().toString().replace("-", ""));
        inv.setInvitedBy(inviter);
        inv.setInvitedUser(targetUser);
        inv.setStatus(InvitationStatus.PENDING);
        inv.setExpiresAt(Instant.now().plus(hours, ChronoUnit.HOURS));

        return dtoMapper.toInvitationDto(invitationRepository.save(inv));
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> listMyInvitations(Long userId) {
        return invitationRepository.findActiveForUser(userId, InvitationStatus.PENDING, Instant.now())
            .stream()
            .filter(i -> i.getRoom().getStatus() == RoomStatus.ACTIVE)
            .map(dtoMapper::toInvitationDto)
            .toList();
    }

    @Transactional
    public RoomDto updateRoomSettings(Long roomId, Long userId, UpdateRoomSettingsRequest req) {
        Room room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        authService.requireHost(room, userId);

        if (req.name() != null && !req.name().isBlank()) room.setName(req.name().trim());
        if (req.isPrivate() != null) room.setPrivate(req.isPrivate());
        if (req.maxMembers() != null) room.setMaxMembers(req.maxMembers());
        if (req.allowDjPlayback() != null) room.setAllowDjPlayback(req.allowDjPlayback());
        if (req.allowListenerAddQueue() != null) room.setAllowListenerAddQueue(req.allowListenerAddQueue());
        if (req.skipThresholdPercent() != null) room.setSkipThresholdPercent(req.skipThresholdPercent());

        Room saved = roomRepository.save(room);
        RoomDto dto = dtoMapper.toRoomDto(saved, memberRepository.countByRoomIdAndActiveTrue(roomId));
        broadcaster.send("/topic/rooms/" + roomId, Map.of("type", "ROOM_SETTINGS_UPDATED", "room", dto));
        return dto;
    }

    @Transactional
    public MemberDto updateMemberRole(Long roomId, Long actorId, Long targetUserId, RoomRole newRole) {
        Room room = authService.requireActiveRoom(roomId);
        authService.requireHost(room, actorId);
        if (newRole == RoomRole.HOST) {
            throw new BadRequestException("Use host transfer endpoint to assign HOST role");
        }
        if (actorId.equals(targetUserId)) {
            throw new BadRequestException("Host cannot demote themselves directly; transfer host first");
        }
        Member target = memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found in room"));
        target.setRole(newRole);
        Member saved = memberRepository.save(target);

        long count = memberRepository.countByRoomIdAndActiveTrue(roomId);
        PresenceEventDto event = new PresenceEventDto(
            roomId,
            saved.getUser().getId(),
            saved.getUser().getUsername(),
            saved.getUser().getDisplayName(),
            saved.getRole(),
            saved.getConnectionStatus(),
            "ROLE_CHANGED",
            count,
            System.currentTimeMillis()
        );
        broadcaster.send("/topic/rooms/" + roomId + "/presence", event);
        broadcaster.send("/topic/rooms/" + roomId, event);
        return dtoMapper.toMemberDto(saved);
    }

    @Transactional
    public void removeMember(Long roomId, Long actorId, Long targetUserId) {
        Room room = authService.requireActiveRoom(roomId);
        authService.requireHost(room, actorId);
        if (actorId.equals(targetUserId)) {
            throw new BadRequestException("Host cannot kick themselves; leave or close the room instead");
        }
        Member target = memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found in room"));
        target.setActive(false);
        target.setConnectionStatus(ConnectionStatus.OFFLINE);
        memberRepository.save(target);

        long count = memberRepository.countByRoomIdAndActiveTrue(roomId);
        PresenceEventDto event = new PresenceEventDto(
            roomId,
            target.getUser().getId(),
            target.getUser().getUsername(),
            target.getUser().getDisplayName(),
            target.getRole(),
            ConnectionStatus.OFFLINE,
            "REMOVED",
            count,
            System.currentTimeMillis()
        );
        broadcaster.send("/topic/rooms/" + roomId + "/presence", event);
        broadcaster.send("/topic/rooms/" + roomId, event);
    }

    @Transactional
    public void closeRoom(Long roomId, Long actorId) {
        Room room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        authService.requireHost(room, actorId);
        room.setStatus(RoomStatus.CLOSED);
        roomRepository.save(room);
        playbackSyncService.cancelAutoAdvance(roomId);
        hostHandoverService.cancelPendingHandover(roomId);
        broadcaster.send("/topic/rooms/" + roomId, Map.of("type", "ROOM_CLOSED", "roomId", roomId, "reason", "Closed by host"));
    }

    private String generateUniqueRoomCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            if (roomRepository.findByRoomCodeIgnoreCase(code).isEmpty()) {
                return code;
            }
        }
        throw new IllegalStateException("Failed to generate unique room code");
    }
}

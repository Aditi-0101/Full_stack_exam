package com.syncroom.service;

import com.syncroom.domain.entity.Member;
import com.syncroom.domain.entity.Room;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.domain.enums.RoomRole;
import com.syncroom.domain.enums.RoomStatus;
import com.syncroom.exception.BadRequestException;
import com.syncroom.exception.ForbiddenException;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.MemberRepository;
import com.syncroom.repository.RoomRepository;
import com.syncroom.repository.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class RoomAuthorizationService {

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;

    public RoomAuthorizationService(
        RoomRepository roomRepository,
        MemberRepository memberRepository,
        UserRepository userRepository
    ) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
    }

    public Room requireActiveRoom(Long roomId) {
        Room room = roomRepository.findById(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        if (room.getStatus() != RoomStatus.ACTIVE) {
            throw new BadRequestException("Room is closed");
        }
        return room;
    }

    public User requireUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    public Member requireActiveMember(Long roomId, Long userId) {
        return memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, userId)
            .orElseThrow(() -> new ForbiddenException("You are not an active member of this room"));
    }

    public boolean isPlatformAdmin(Long userId) {
        return userRepository.findById(userId)
            .map(u -> u.getPlatformRole() == PlatformRole.ADMIN)
            .orElse(false);
    }

    public Member requirePlaybackPermission(Room room, Long userId) {
        Member member = requireActiveMember(room.getId(), userId);
        if (member.getRole() == RoomRole.HOST) {
            return member;
        }
        if (member.getRole() == RoomRole.DJ && room.isAllowDjPlayback()) {
            return member;
        }
        throw new ForbiddenException("Only the host" + (room.isAllowDjPlayback() ? " or authorized DJs" : "") + " can control playback");
    }

    public Member requireQueueAddPermission(Room room, Long userId) {
        Member member = requireActiveMember(room.getId(), userId);
        if (member.getRole() == RoomRole.HOST || member.getRole() == RoomRole.DJ) {
            return member;
        }
        if (member.getRole() == RoomRole.LISTENER && room.isAllowListenerAddQueue()) {
            return member;
        }
        throw new ForbiddenException("Listeners are not permitted to add tracks in this room");
    }

    public Member requireQueueManagePermission(Room room, Long userId) {
        Member member = requireActiveMember(room.getId(), userId);
        if (member.getRole() == RoomRole.HOST || member.getRole() == RoomRole.DJ) {
            return member;
        }
        throw new ForbiddenException("Only the host or a DJ can reorder or remove queue items");
    }

    public Member requireHost(Room room, Long userId) {
        Member member = requireActiveMember(room.getId(), userId);
        if (member.getRole() != RoomRole.HOST) {
            throw new ForbiddenException("Only the room host can perform this action");
        }
        return member;
    }
}

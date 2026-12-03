package com.syncroom.service;

import com.syncroom.domain.entity.Room;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomStatus;
import com.syncroom.dto.admin.AdminStatsDto;
import com.syncroom.dto.admin.AdminUserUpdateRequest;
import com.syncroom.dto.auth.UserSummaryDto;
import com.syncroom.dto.room.RoomDto;
import com.syncroom.exception.ResourceNotFoundException;
import com.syncroom.repository.MemberRepository;
import com.syncroom.repository.RoomRepository;
import com.syncroom.repository.TrackRepository;
import com.syncroom.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final TrackRepository trackRepository;
    private final DtoMapper dtoMapper;
    private final SimpMessagingTemplate messagingTemplate;

    public AdminService(
        UserRepository userRepository,
        RoomRepository roomRepository,
        MemberRepository memberRepository,
        TrackRepository trackRepository,
        DtoMapper dtoMapper,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.trackRepository = trackRepository;
        this.dtoMapper = dtoMapper;
        this.messagingTemplate = messagingTemplate;
    }

    public AdminStatsDto getStats() {
        List<User> allUsers = userRepository.findAll();
        long enabledCount = allUsers.stream().filter(User::isEnabled).count();
        return new AdminStatsDto(
            allUsers.size(),
            enabledCount,
            roomRepository.count(),
            roomRepository.countByStatus(RoomStatus.ACTIVE),
            trackRepository.count(),
            memberRepository.countByActiveTrueAndConnectionStatus(ConnectionStatus.ONLINE)
        );
    }

    public List<UserSummaryDto> listUsers() {
        return userRepository.findAll().stream()
            .map(dtoMapper::toUserSummary)
            .toList();
    }

    @Transactional
    public UserSummaryDto updateUser(Long userId, AdminUserUpdateRequest req) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (req.enabled() != null) {
            user.setEnabled(req.enabled());
        }
        if (req.platformRole() != null) {
            user.setPlatformRole(req.platformRole());
        }
        return dtoMapper.toUserSummary(userRepository.save(user));
    }

    public List<RoomDto> listAllRooms() {
        return roomRepository.findAll().stream()
            .map(r -> dtoMapper.toRoomDto(r, memberRepository.countByRoomIdAndActiveTrue(r.getId())))
            .toList();
    }

    @Transactional
    public RoomDto closeRoom(Long roomId) {
        Room room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        room.setStatus(RoomStatus.CLOSED);
        Room saved = roomRepository.save(room);
        messagingTemplate.convertAndSend(
            "/topic/rooms/" + roomId,
            Map.of("type", "ROOM_CLOSED", "roomId", roomId, "reason", "Closed by platform moderator")
        );
        return dtoMapper.toRoomDto(saved, memberRepository.countByRoomIdAndActiveTrue(roomId));
    }
}

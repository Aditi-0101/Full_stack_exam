package com.syncroom.controller;

import com.syncroom.dto.room.*;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.RoomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    public ResponseEntity<RoomDto> createRoom(
        @Valid @RequestBody CreateRoomRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(roomService.createRoom(request, principal.getId()));
    }

    @GetMapping
    public ResponseEntity<List<RoomDto>> listPublicRooms() {
        return ResponseEntity.ok(roomService.listPublicRooms());
    }

    @GetMapping("/recent")
    public ResponseEntity<List<RoomDto>> listRecentRooms(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roomService.listUserRecentRooms(principal.getId()));
    }

    @GetMapping("/invitations")
    public ResponseEntity<List<InvitationDto>> listMyInvitations(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roomService.listMyInvitations(principal.getId()));
    }

    @PostMapping("/join-by-code")
    public ResponseEntity<RoomDto> joinByCode(
        @RequestBody JoinByCodeRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(roomService.joinByCodeOrToken(request, principal.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RoomSnapshotDto> getRoomSnapshot(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(roomService.getRoomSnapshot(id, principal.getId()));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<RoomDto> joinRoom(
        @PathVariable Long id,
        @RequestBody(required = false) JoinRoomRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        String token = request != null ? request.inviteToken() : null;
        return ResponseEntity.ok(roomService.joinRoom(id, principal.getId(), token));
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leaveRoom(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        roomService.leaveRoom(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<MemberDto>> getMembers(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(roomService.getMembers(id, principal.getId()));
    }

    @PostMapping("/{id}/invite")
    public ResponseEntity<InvitationDto> createInvitation(
        @PathVariable Long id,
        @Valid @RequestBody(required = false) InviteRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(roomService.createInvitation(id, principal.getId(), request));
    }

    @PatchMapping("/{id}/settings")
    public ResponseEntity<RoomDto> updateSettings(
        @PathVariable Long id,
        @Valid @RequestBody UpdateRoomSettingsRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(roomService.updateRoomSettings(id, principal.getId(), request));
    }

    @PutMapping("/{id}/members/{targetUserId}/role")
    public ResponseEntity<MemberDto> updateMemberRole(
        @PathVariable Long id,
        @PathVariable Long targetUserId,
        @Valid @RequestBody UpdateMemberRoleRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(roomService.updateMemberRole(id, principal.getId(), targetUserId, request.role()));
    }

    @DeleteMapping("/{id}/members/{targetUserId}")
    public ResponseEntity<Void> removeMember(
        @PathVariable Long id,
        @PathVariable Long targetUserId,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        roomService.removeMember(id, principal.getId(), targetUserId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<Void> closeRoom(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        roomService.closeRoom(id, principal.getId());
        return ResponseEntity.noContent().build();
    }
}

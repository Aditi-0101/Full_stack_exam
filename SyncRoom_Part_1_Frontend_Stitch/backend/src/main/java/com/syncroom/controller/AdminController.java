package com.syncroom.controller;

import com.syncroom.dto.admin.AdminStatsDto;
import com.syncroom.dto.admin.AdminUserUpdateRequest;
import com.syncroom.dto.auth.UserSummaryDto;
import com.syncroom.dto.room.RoomDto;
import com.syncroom.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsDto> getStats() {
        return ResponseEntity.ok(adminService.getStats());
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserSummaryDto>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{userId}")
    public ResponseEntity<UserSummaryDto> updateUser(
        @PathVariable Long userId,
        @RequestBody AdminUserUpdateRequest request
    ) {
        return ResponseEntity.ok(adminService.updateUser(userId, request));
    }

    @GetMapping("/rooms")
    public ResponseEntity<List<RoomDto>> listRooms() {
        return ResponseEntity.ok(adminService.listAllRooms());
    }

    @PostMapping("/rooms/{roomId}/close")
    public ResponseEntity<RoomDto> closeRoom(@PathVariable Long roomId) {
        return ResponseEntity.ok(adminService.closeRoom(roomId));
    }
}

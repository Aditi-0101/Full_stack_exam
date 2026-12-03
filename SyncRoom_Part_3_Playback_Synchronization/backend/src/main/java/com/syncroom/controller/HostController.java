package com.syncroom.controller;

import com.syncroom.dto.host.HostChangedEventDto;
import com.syncroom.dto.host.TransferHostRequest;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.HostHandoverService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rooms/{id}/host")
public class HostController {

    private final HostHandoverService hostHandoverService;

    public HostController(HostHandoverService hostHandoverService) {
        this.hostHandoverService = hostHandoverService;
    }

    @PostMapping("/transfer")
    public ResponseEntity<HostChangedEventDto> transferHost(
        @PathVariable Long id,
        @Valid @RequestBody TransferHostRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(hostHandoverService.transferHost(id, principal.getId(), request.targetUserId()));
    }
}

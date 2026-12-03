package com.syncroom.controller;

import com.syncroom.dto.vote.SkipVoteRequest;
import com.syncroom.dto.vote.VoteStatusDto;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.VoteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rooms/{id}/votes")
public class VoteController {

    private final VoteService voteService;

    public VoteController(VoteService voteService) {
        this.voteService = voteService;
    }

    @GetMapping
    public ResponseEntity<VoteStatusDto> getVoteStatus(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(voteService.getVoteStatus(id, principal.getId()));
    }

    @PostMapping("/skip")
    public ResponseEntity<VoteStatusDto> voteSkip(
        @PathVariable Long id,
        @RequestBody(required = false) SkipVoteRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(voteService.voteSkip(id, principal.getId(), request));
    }
}

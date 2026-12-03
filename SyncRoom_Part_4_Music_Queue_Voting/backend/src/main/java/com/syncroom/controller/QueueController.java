package com.syncroom.controller;

import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.queue.QueueItemDto;
import com.syncroom.dto.queue.ReorderQueueRequest;
import com.syncroom.security.UserPrincipal;
import com.syncroom.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rooms/{id}/queue")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @GetMapping
    public ResponseEntity<List<QueueItemDto>> getQueue(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(queueService.getQueue(id, principal.getId()));
    }

    @PostMapping
    public ResponseEntity<List<QueueItemDto>> addTrack(
        @PathVariable Long id,
        @Valid @RequestBody AddQueueItemRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(queueService.addTrack(id, principal.getId(), request));
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<List<QueueItemDto>> removeItem(
        @PathVariable Long id,
        @PathVariable Long itemId,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(queueService.removeItem(id, principal.getId(), itemId));
    }

    @PutMapping("/reorder")
    public ResponseEntity<List<QueueItemDto>> reorderQueue(
        @PathVariable Long id,
        @Valid @RequestBody ReorderQueueRequest request,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(queueService.reorderQueue(id, principal.getId(), request));
    }
}

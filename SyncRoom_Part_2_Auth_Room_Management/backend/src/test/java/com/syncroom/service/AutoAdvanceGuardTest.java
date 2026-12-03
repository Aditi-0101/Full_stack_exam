package com.syncroom.service;

import com.syncroom.domain.entity.PlaybackState;
import com.syncroom.domain.entity.Room;
import com.syncroom.domain.entity.Track;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.room.CreateRoomRequest;
import com.syncroom.repository.PlaybackStateRepository;
import com.syncroom.repository.TrackRepository;
import com.syncroom.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AutoAdvanceGuardTest {

    @Autowired private UserRepository userRepository;
    @Autowired private TrackRepository trackRepository;
    @Autowired private PlaybackStateRepository playbackStateRepository;
    @Autowired private RoomService roomService;
    @Autowired private QueueService queueService;
    @Autowired private PlaybackSyncService playbackSyncService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void staleSequenceCannotTriggerDuplicateAutomaticTrackAdvance() {
        String uname = "adv_" + UUID.randomUUID().toString().substring(0, 6);
        User user = new User();
        user.setUsername(uname);
        user.setEmail(uname + "@example.com");
        user.setDisplayName("Advance Tester");
        user.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        user.setPlatformRole(PlatformRole.USER);
        user.setEnabled(true);
        user = userRepository.save(user);

        var room = roomService.createRoom(new CreateRoomRequest("Auto Advance Guard", false, 10, false, true, 50), user.getId());
        List<Track> tracks = trackRepository.findAll();
        queueService.addTrack(room.id(), user.getId(), new AddQueueItemRequest(tracks.get(0).getId(), false));
        queueService.addTrack(room.id(), user.getId(), new AddQueueItemRequest(tracks.get(1).getId(), false));
        queueService.addTrack(room.id(), user.getId(), new AddQueueItemRequest(tracks.get(2).getId(), false));

        PlaybackState psBefore = playbackStateRepository.findByRoomId(room.id()).orElseThrow();
        long currentSeq = psBefore.getSequenceNumber();
        long firstTrackId = psBefore.getCurrentTrack().getId();

        // Stale sequence number must be ignored
        playbackSyncService.executeAutoAdvanceIfCurrent(room.id(), currentSeq - 1, firstTrackId);
        PlaybackState afterStale = playbackStateRepository.findByRoomId(room.id()).orElseThrow();
        assertThat(afterStale.getCurrentTrack().getId()).isEqualTo(firstTrackId);
        assertThat(afterStale.getSequenceNumber()).isEqualTo(currentSeq);

        // Matching sequence advances exactly once to track 1
        playbackSyncService.executeAutoAdvanceIfCurrent(room.id(), currentSeq, firstTrackId);
        PlaybackState afterFirst = playbackStateRepository.findByRoomId(room.id()).orElseThrow();
        assertThat(afterFirst.getCurrentTrack().getId()).isEqualTo(tracks.get(1).getId());
        assertThat(afterFirst.getSequenceNumber()).isEqualTo(currentSeq + 1);

        // Repeating the same old sequence (e.g. from duplicate timer/race) is ignored
        playbackSyncService.executeAutoAdvanceIfCurrent(room.id(), currentSeq, firstTrackId);
        PlaybackState afterDup = playbackStateRepository.findByRoomId(room.id()).orElseThrow();
        assertThat(afterDup.getCurrentTrack().getId()).isEqualTo(tracks.get(1).getId());
        assertThat(afterDup.getSequenceNumber()).isEqualTo(currentSeq + 1);
    }
}

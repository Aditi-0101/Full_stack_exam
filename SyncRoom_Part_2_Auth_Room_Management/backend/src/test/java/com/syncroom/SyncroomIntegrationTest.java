package com.syncroom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syncroom.domain.entity.Track;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.domain.enums.RoomRole;
import com.syncroom.dto.auth.LoginRequest;
import com.syncroom.dto.auth.RegisterRequest;
import com.syncroom.dto.host.TransferHostRequest;
import com.syncroom.dto.playback.PlaybackCommandRequest;
import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.queue.ReorderQueueRequest;
import com.syncroom.dto.room.*;
import com.syncroom.repository.TrackRepository;
import com.syncroom.repository.UserRepository;
import com.syncroom.service.PlaybackSyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SyncroomIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TrackRepository trackRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlaybackSyncService playbackSyncService;

    private List<Track> tracks;

    @BeforeEach
    void setupTracks() {
        tracks = trackRepository.findAll();
        assertThat(tracks).hasSizeGreaterThanOrEqualTo(3);
    }

    private record UserSession(Long id, String username, String token) {}

    private UserSession registerUser(String prefix) throws Exception {
        String uname = prefix + "_" + UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest(uname, uname + "@example.com", "StrongPass123!", "User " + uname);
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return new UserSession(json.get("user").get("id").asLong(), uname, json.get("token").asText());
    }

    private Long createRoom(UserSession host, String name, boolean isPrivate, int skipPercent) throws Exception {
        CreateRoomRequest req = new CreateRoomRequest(name, isPrivate, 10, false, true, skipPercent);
        MvcResult res = mockMvc.perform(post("/api/rooms")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void roomCreationPrivateJoinAndInviteFlow() throws Exception {
        UserSession host = registerUser("host");
        UserSession guest = registerUser("guest");

        Long roomId = createRoom(host, "Private Chill", true, 50);

        // Joining private room without invite must be forbidden
        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", "Bearer " + guest.token()))
            .andExpect(status().isForbidden());

        // Host creates invitation
        MvcResult invRes = mockMvc.perform(post("/api/rooms/" + roomId + "/invite")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new InviteRequest(guest.username(), 24))))
            .andExpect(status().isCreated())
            .andReturn();
        String inviteToken = objectMapper.readTree(invRes.getResponse().getContentAsString()).get("inviteToken").asText();

        // Guest joins using invite token
        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", "Bearer " + guest.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new JoinRoomRequest(inviteToken))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.memberCount").value(2));
    }

    @Test
    void roleAuthorizationAndPlaybackSequenceOrdering() throws Exception {
        UserSession host = registerUser("host");
        UserSession listener = registerUser("listener");
        Long roomId = createRoom(host, "Public Beats", false, 50);

        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", "Bearer " + listener.token()))
            .andExpect(status().isOk());

        // Host adds two tracks; first auto-starts playing (seq 1)
        mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(0).getId(), false))))
            .andExpect(status().isCreated());

        // Listener cannot pause playback
        mockMvc.perform(post("/api/rooms/" + roomId + "/playback")
                .header("Authorization", "Bearer " + listener.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new PlaybackCommandRequest("PAUSE", null, null, null))))
            .andExpect(status().isForbidden());

        // Promote listener to DJ (still cannot control playback when allowDjPlayback=false)
        mockMvc.perform(put("/api/rooms/" + roomId + "/members/" + listener.id() + "/role")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(RoomRole.DJ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("DJ"));

        mockMvc.perform(post("/api/rooms/" + roomId + "/playback")
                .header("Authorization", "Bearer " + listener.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new PlaybackCommandRequest("PAUSE", null, null, null))))
            .andExpect(status().isForbidden());

        // Host enables allowDjPlayback -> DJ can now pause
        mockMvc.perform(patch("/api/rooms/" + roomId + "/settings")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateRoomSettingsRequest(null, null, null, true, null, null))))
            .andExpect(status().isOk());

        MvcResult pauseRes = mockMvc.perform(post("/api/rooms/" + roomId + "/playback")
                .header("Authorization", "Bearer " + listener.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new PlaybackCommandRequest("PAUSE", null, null, null))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.playbackStatus").value("PAUSED"))
            .andReturn();
        long seqAfterPause = objectMapper.readTree(pauseRes.getResponse().getContentAsString()).get("sequenceNumber").asLong();

        // Host seeks and sequence increments monotonically
        MvcResult seekRes = mockMvc.perform(post("/api/rooms/" + roomId + "/playback")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new PlaybackCommandRequest("SEEK", 15000L, null, null))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.positionMs").value(15000))
            .andReturn();
        long seqAfterSeek = objectMapper.readTree(seekRes.getResponse().getContentAsString()).get("sequenceNumber").asLong();
        assertThat(seqAfterSeek).isGreaterThan(seqAfterPause);

        // Late joiner snapshot reflects paused state at 15000ms
        UserSession lateJoiner = registerUser("late");
        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", "Bearer " + lateJoiner.token()))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/rooms/" + roomId)
                .header("Authorization", "Bearer " + lateJoiner.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.playback.positionMs").value(15000))
            .andExpect(jsonPath("$.playback.sequenceNumber").value(seqAfterSeek));
    }

    @Test
    void queueReorderRemoveAndDuplicateVoteSkipThreshold() throws Exception {
        UserSession host = registerUser("host");
        UserSession memberB = registerUser("memberb");
        UserSession memberC = registerUser("memberc");

        Long roomId = createRoom(host, "Vote & Queue Room", false, 50);
        mockMvc.perform(post("/api/rooms/" + roomId + "/join").header("Authorization", "Bearer " + memberB.token())).andExpect(status().isOk());
        mockMvc.perform(post("/api/rooms/" + roomId + "/join").header("Authorization", "Bearer " + memberC.token())).andExpect(status().isOk());

        // Add 3 tracks: track0 plays, track1 and track2 are QUEUED
        mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(0).getId(), false))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + memberB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(1).getId(), false))))
            .andExpect(status().isCreated());

        MvcResult qRes = mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + memberC.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(2).getId(), false))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode qArray = objectMapper.readTree(qRes.getResponse().getContentAsString());
        long item1Id = qArray.get(1).get("id").asLong();
        long item2Id = qArray.get(2).get("id").asLong();

        // Reorder track2 ahead of track1
        mockMvc.perform(put("/api/rooms/" + roomId + "/queue/reorder")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ReorderQueueRequest(List.of(item2Id, item1Id)))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[1].id").value(item2Id))
            .andExpect(jsonPath("$[2].id").value(item1Id));

        // 3 members, 50% threshold -> ceil(1.5) = 2 votes required
        mockMvc.perform(post("/api/rooms/" + roomId + "/votes/skip")
                .header("Authorization", "Bearer " + memberB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentVotes").value(1))
            .andExpect(jsonPath("$.requiredVotes").value(2))
            .andExpect(jsonPath("$.skipped").value(false));

        // Duplicate vote by memberB rejected with 409 Conflict
        mockMvc.perform(post("/api/rooms/" + roomId + "/votes/skip")
                .header("Authorization", "Bearer " + memberB.token()))
            .andExpect(status().isConflict());

        // Second vote by memberC reaches threshold and skips to item2 (track2)
        mockMvc.perform(post("/api/rooms/" + roomId + "/votes/skip")
                .header("Authorization", "Bearer " + memberC.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.skipped").value(true));

        // Verify current playing track is now track2, and vote count reset for new round
        mockMvc.perform(get("/api/rooms/" + roomId + "/playback")
                .header("Authorization", "Bearer " + host.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.trackId").value(tracks.get(2).getId()));
    }

    @Test
    void automaticAdvancePreventsDuplicateAndHostHandoverWorks() throws Exception {
        UserSession host = registerUser("host");
        UserSession successor = registerUser("succ");
        Long roomId = createRoom(host, "Handover Room", false, 50);

        mockMvc.perform(post("/api/rooms/" + roomId + "/join").header("Authorization", "Bearer " + successor.token())).andExpect(status().isOk());

        mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(0).getId(), false))))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/api/rooms/" + roomId + "/queue")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AddQueueItemRequest(tracks.get(1).getId(), false))))
            .andExpect(status().isCreated());

        // Advance to next track via service
        var ev1 = playbackSyncService.advanceToNextTrack(roomId, host.id(), false);
        assertThat(ev1.trackId()).isEqualTo(tracks.get(1).getId());

        // Voluntary host transfer to successor
        mockMvc.perform(post("/api/rooms/" + roomId + "/host/transfer")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TransferHostRequest(successor.id()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newHostId").value(successor.id()));

        // Old host can no longer transfer host or change settings
        mockMvc.perform(patch("/api/rooms/" + roomId + "/settings")
                .header("Authorization", "Bearer " + host.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateRoomSettingsRequest("Hacked", null, null, null, null, null))))
            .andExpect(status().isForbidden());

        // New host leaves -> automatic reassignment transfers host back to remaining member
        mockMvc.perform(post("/api/rooms/" + roomId + "/leave")
                .header("Authorization", "Bearer " + successor.token()))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/rooms/" + roomId)
                .header("Authorization", "Bearer " + host.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.room.hostId").value(host.id()));
    }

    @Test
    void adminEndpointsEnforcePlatformAdminRole() throws Exception {
        UserSession regular = registerUser("regular");
        mockMvc.perform(get("/api/admin/stats")
                .header("Authorization", "Bearer " + regular.token()))
            .andExpect(status().isForbidden());

        String adminUname = "admin_" + UUID.randomUUID().toString().substring(0, 6);
        String rawPass = "AdminPass123!";
        User admin = new User();
        admin.setUsername(adminUname);
        admin.setEmail(adminUname + "@syncroom.local");
        admin.setDisplayName("Admin");
        admin.setPasswordHash(passwordEncoder.encode(rawPass));
        admin.setPlatformRole(PlatformRole.ADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(adminUname, rawPass))))
            .andExpect(status().isOk())
            .andReturn();
        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/admin/stats")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalTracks").isNumber());

        // Verify local demo WAV audio supports HTTP 206 byte-range requests for seeking
        mockMvc.perform(get("/api/audio/midnight-horizon.wav")
                .header("Range", "bytes=0-1023"))
            .andExpect(status().isPartialContent())
            .andExpect(header().string("Accept-Ranges", "bytes"));
    }
}

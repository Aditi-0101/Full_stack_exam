package com.syncroom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syncroom.domain.entity.Track;
import com.syncroom.dto.auth.RegisterRequest;
import com.syncroom.dto.playback.ClockSyncPingRequest;
import com.syncroom.dto.playback.ClockSyncPongResponse;
import com.syncroom.dto.playback.PlaybackCommandRequest;
import com.syncroom.dto.playback.PlaybackEventDto;
import com.syncroom.dto.queue.AddQueueItemRequest;
import com.syncroom.dto.room.CreateRoomRequest;
import com.syncroom.repository.TrackRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import java.lang.reflect.Type;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketSecurityIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TrackRepository trackRepository;

    private String registerAndGetToken(String prefix) throws Exception {
        String uname = prefix + "_" + UUID.randomUUID().toString().substring(0, 6);
        ResponseEntity<String> res = restTemplate.postForEntity(
            "/api/auth/register",
            new RegisterRequest(uname, uname + "@example.com", "StrongPass123!", "WS " + uname),
            String.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode json = objectMapper.readTree(res.getBody());
        return json.get("token").asText();
    }

    private WebSocketStompClient createStompClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        client.setMessageConverter(converter);
        return client;
    }

    @Test
    void unauthenticatedStompConnectIsRejected() {
        WebSocketStompClient client = createStompClient();
        String url = "ws://localhost:" + port + "/ws-native";
        assertThatThrownBy(() ->
            client.connectAsync(url, new WebSocketHttpHeaders(), new StompHeaders(), new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS)
        ).isInstanceOf(Exception.class);
    }

    @Test
    void authenticatedClockSyncAndPlaybackBroadcastWork() throws Exception {
        String hostToken = registerAndGetToken("wshost");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(hostToken);
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> roomRes = restTemplate.exchange(
            "/api/rooms",
            HttpMethod.POST,
            new HttpEntity<>(new CreateRoomRequest("WS Sync Room", false, 10, false, true, 50), headers),
            String.class
        );
        long roomId = objectMapper.readTree(roomRes.getBody()).get("id").asLong();

        List<Track> tracks = trackRepository.findAll();
        restTemplate.exchange(
            "/api/rooms/" + roomId + "/queue",
            HttpMethod.POST,
            new HttpEntity<>(new AddQueueItemRequest(tracks.get(0).getId(), false), headers),
            String.class
        );

        WebSocketStompClient client = createStompClient();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + hostToken);

        StompSession session = client.connectAsync(
            "ws://localhost:" + port + "/ws-native",
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        CompletableFuture<ClockSyncPongResponse> pongFuture = new CompletableFuture<>();
        session.subscribe("/user/queue/clock-sync", new StompFrameHandler() {
            @Override public Type getPayloadType(StompHeaders h) { return ClockSyncPongResponse.class; }
            @Override public void handleFrame(StompHeaders h, Object payload) {
                pongFuture.complete((ClockSyncPongResponse) payload);
            }
        });

        CompletableFuture<PlaybackEventDto> playbackFuture = new CompletableFuture<>();
        session.subscribe("/topic/rooms/" + roomId + "/playback", new StompFrameHandler() {
            @Override public Type getPayloadType(StompHeaders h) { return PlaybackEventDto.class; }
            @Override public void handleFrame(StompHeaders h, Object payload) {
                playbackFuture.complete((PlaybackEventDto) payload);
            }
        });

        long t1 = System.currentTimeMillis();
        session.send("/app/rooms/" + roomId + "/clock-sync", new ClockSyncPingRequest(t1));
        ClockSyncPongResponse pong = pongFuture.get(5, TimeUnit.SECONDS);
        assertThat(pong.clientSendTimeMs()).isEqualTo(t1);
        assertThat(pong.serverReceiveTimeMs()).isPositive();
        assertThat(pong.serverSendTimeMs()).isGreaterThanOrEqualTo(pong.serverReceiveTimeMs());

        session.send("/app/rooms/" + roomId + "/playback", new PlaybackCommandRequest("PAUSE", null, null, null));
        PlaybackEventDto event = playbackFuture.get(5, TimeUnit.SECONDS);
        assertThat(event.roomId()).isEqualTo(roomId);
        assertThat(event.sequenceNumber()).isGreaterThanOrEqualTo(2L);

        session.disconnect();
    }
}

package com.syncroom.service;

import com.syncroom.domain.entity.Member;
import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.dto.presence.PresenceEventDto;
import com.syncroom.repository.MemberRepository;
import com.syncroom.security.UserPrincipal;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PresenceService {

    private static final Pattern ROOM_TOPIC_PATTERN = Pattern.compile("^/topic/rooms/(\\d+)(?:/.*)?$");

    private final MemberRepository memberRepository;
    private final HostHandoverService hostHandoverService;
    private final AfterCommitBroadcaster broadcaster;

    // sessionId -> set of (roomId, userId)
    private final Map<String, Set<SessionRoomKey>> sessionSubscriptions = new ConcurrentHashMap<>();

    public record SessionRoomKey(Long roomId, Long userId) {}

    public PresenceService(
        MemberRepository memberRepository,
        HostHandoverService hostHandoverService,
        AfterCommitBroadcaster broadcaster
    ) {
        this.memberRepository = memberRepository;
        this.hostHandoverService = hostHandoverService;
        this.broadcaster = broadcaster;
    }

    @EventListener
    @Transactional
    public void handleSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String dest = accessor.getDestination();
        if (dest == null) return;
        Matcher matcher = ROOM_TOPIC_PATTERN.matcher(dest);
        if (!matcher.matches()) return;

        Long roomId = Long.parseLong(matcher.group(1));
        UserPrincipal principal = extractPrincipal(accessor);
        if (principal == null) return;

        String sessionId = accessor.getSessionId();
        if (sessionId != null) {
            sessionSubscriptions
                .computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet())
                .add(new SessionRoomKey(roomId, principal.getId()));
        }

        markConnectionStatus(roomId, principal.getId(), ConnectionStatus.ONLINE);
    }

    @EventListener
    @Transactional
    public void handleDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        if (sessionId == null) return;

        Set<SessionRoomKey> keys = sessionSubscriptions.remove(sessionId);
        if (keys == null || keys.isEmpty()) return;

        for (SessionRoomKey key : keys) {
            boolean hasOtherSession = sessionSubscriptions.values().stream()
                .anyMatch(set -> set.contains(key));
            if (!hasOtherSession) {
                markConnectionStatus(key.roomId(), key.userId(), ConnectionStatus.OFFLINE);
                hostHandoverService.scheduleGracefulHandoverIfHost(key.roomId(), key.userId());
            }
        }
    }

    @Transactional
    public void markConnectionStatus(Long roomId, Long userId, ConnectionStatus status) {
        Optional<Member> opt = memberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, userId);
        if (opt.isEmpty()) return;

        Member member = opt.get();
        ConnectionStatus prev = member.getConnectionStatus();
        member.setConnectionStatus(status);
        member.setLastActiveAt(Instant.now());
        memberRepository.save(member);

        if (status == ConnectionStatus.ONLINE) {
            hostHandoverService.cancelPendingHandover(roomId);
        }

        if (prev != status) {
            long count = memberRepository.countByRoomIdAndActiveTrue(roomId);
            PresenceEventDto dto = new PresenceEventDto(
                roomId,
                member.getUser().getId(),
                member.getUser().getUsername(),
                member.getUser().getDisplayName(),
                member.getRole(),
                status,
                status == ConnectionStatus.ONLINE ? "ONLINE" : "OFFLINE",
                count,
                System.currentTimeMillis()
            );
            broadcaster.send("/topic/rooms/" + roomId + "/presence", dto);
            broadcaster.send("/topic/rooms/" + roomId, dto);
        }
    }

    private UserPrincipal extractPrincipal(SimpMessageHeaderAccessor accessor) {
        if (accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
            && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}

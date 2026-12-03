package com.syncroom.security;

import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.exception.ForbiddenException;
import com.syncroom.repository.MemberRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern ROOM_DEST_PATTERN = Pattern.compile("^/(?:topic|app)/rooms/(\\d+)(?:/.*)?$");

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final MemberRepository memberRepository;

    public WebSocketAuthChannelInterceptor(
        JwtService jwtService,
        CustomUserDetailsService userDetailsService,
        MemberRepository memberRepository
    ) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.memberRepository = memberRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command)) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new ForbiddenException("Missing Bearer token in STOMP CONNECT");
            }
            String token = authHeader.substring(7).trim();
            String username = jwtService.extractUsername(token);
            UserPrincipal principal = (UserPrincipal) userDetailsService.loadUserByUsername(username);
            if (!jwtService.isTokenValid(token, principal)) {
                throw new ForbiddenException("Invalid or expired JWT token");
            }
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
            );
            accessor.setUser(auth);
        } else if (StompCommand.SUBSCRIBE.equals(command) || StompCommand.SEND.equals(command)) {
            Principal user = accessor.getUser();
            if (!(user instanceof UsernamePasswordAuthenticationToken auth)
                || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
                throw new ForbiddenException("Unauthenticated WebSocket operation");
            }
            String destination = accessor.getDestination();
            if (destination != null) {
                Matcher matcher = ROOM_DEST_PATTERN.matcher(destination);
                if (matcher.matches()) {
                    Long roomId = Long.parseLong(matcher.group(1));
                    boolean isAdmin = principal.getPlatformRole() == PlatformRole.ADMIN;
                    boolean isActiveMember = memberRepository
                        .findByRoomIdAndUserIdAndActiveTrue(roomId, principal.getId())
                        .isPresent();
                    if (!isActiveMember && !isAdmin) {
                        throw new ForbiddenException("Not authorized to access room " + roomId);
                    }
                }
            }
        }
        return message;
    }
}

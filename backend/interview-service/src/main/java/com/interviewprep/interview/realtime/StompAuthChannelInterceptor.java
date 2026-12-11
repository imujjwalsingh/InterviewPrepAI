package com.interviewprep.interview.realtime;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

/**
 * Authenticates STOMP CONNECT with the same JWT as the REST API, and authorises every SUBSCRIBE: a user may only
 * subscribe to their own session's topic and their own error queue. Without the SUBSCRIBE check, anyone who
 * guessed a session id could watch someone else's interview.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern SESSION_TOPIC = Pattern.compile("^/topic/session/([0-9a-fA-F-]{36})$");
    private static final String USER_ERRORS = "/user/queue/errors";

    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter authenticationConverter;
    private final SessionAccessChecker accessChecker;

    public StompAuthChannelInterceptor(JwtDecoder jwtDecoder, JwtAuthenticationConverter authenticationConverter,
            SessionAccessChecker accessChecker) {
        this.jwtDecoder = jwtDecoder;
        this.authenticationConverter = authenticationConverter;
        this.accessChecker = accessChecker;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
        } else if (command == StompCommand.SUBSCRIBE) {
            authorizeSubscription(accessor);
        } else if (command == StompCommand.SEND && accessor.getUser() == null) {
            throw new MessageDeliveryException("Not authenticated");
        }
        return message;
    }

    private AbstractAuthenticationToken authenticate(String header) {
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new MessageDeliveryException("Missing bearer token in CONNECT headers");
        }
        try {
            Jwt jwt = jwtDecoder.decode(header.substring(7).trim());
            return authenticationConverter.convert(jwt);
        } catch (JwtException e) {
            throw new MessageDeliveryException("Invalid or expired token");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new MessageDeliveryException("Not authenticated");
        }
        String destination = accessor.getDestination();
        if (USER_ERRORS.equals(destination)) {
            return;
        }
        Matcher m = destination == null ? null : SESSION_TOPIC.matcher(destination);
        if (m == null || !m.matches()) {
            throw new MessageDeliveryException("Subscription to " + destination + " is not allowed");
        }
        UUID userId = UUID.fromString(accessor.getUser().getName());
        if (!accessChecker.canAccess(userId, UUID.fromString(m.group(1)))) {
            throw new MessageDeliveryException("Not your session");
        }
    }
}

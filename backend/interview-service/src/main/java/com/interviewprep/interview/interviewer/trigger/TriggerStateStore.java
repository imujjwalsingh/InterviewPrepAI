package com.interviewprep.interview.interviewer.trigger;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Trigger state in a Redis hash per session ({@code ip:trigger:<id>}, 3 h TTL). If Redis is unavailable the interviewer
 * simply stays quiet (no unsolicited interventions); the interview itself is unaffected.
 */
@Component
public class TriggerStateStore {

    private static final Logger log = LoggerFactory.getLogger(TriggerStateStore.class);
    private static final Duration TTL = Duration.ofHours(3);

    private final StringRedisTemplate redis;

    public TriggerStateStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public TriggerState load(UUID sessionId) {
        try {
            Map<Object, Object> h = redis.opsForHash().entries(key(sessionId));
            if (h.isEmpty()) {
                return TriggerState.initial();
            }
            return new TriggerState(instant(h, "lastProgressAt"), str(h, "lastCodeHash"), integer(h, "codeLines"),
                    integer(h, "failureStreak"), str(h, "failureVerdict"), instant(h, "lastInterventionAt"),
                    instant(h, "lastDirectionCheckAt"), integer(h, "linesAtDirectionCheck"));
        } catch (RuntimeException e) {
            log.debug("Trigger state unavailable for {}: {}", sessionId, e.getMessage());
            return TriggerState.initial();
        }
    }

    public void save(UUID sessionId, TriggerState s) {
        Map<String, String> h = new HashMap<>();
        put(h, "lastProgressAt", s.lastProgressAt());
        put(h, "lastCodeHash", s.lastCodeHash());
        h.put("codeLines", String.valueOf(s.codeLines()));
        h.put("failureStreak", String.valueOf(s.failureStreak()));
        put(h, "failureVerdict", s.failureVerdict());
        put(h, "lastInterventionAt", s.lastInterventionAt());
        put(h, "lastDirectionCheckAt", s.lastDirectionCheckAt());
        h.put("linesAtDirectionCheck", String.valueOf(s.linesAtDirectionCheck()));
        try {
            redis.opsForHash().putAll(key(sessionId), h);
            redis.expire(key(sessionId), TTL);
        } catch (RuntimeException e) {
            log.debug("Could not save trigger state for {}: {}", sessionId, e.getMessage());
        }
    }

    /**
     * Cross-instance guard for unsolicited messages (heartbeat jobs on several instances may see the same idle session).
     */
    public boolean tryClaim(UUID sessionId, String action, Duration ttl) {
        try {
            return Boolean.TRUE.equals(redis.opsForValue()
                    .setIfAbsent("ip:claim:" + action + ":" + sessionId, "1", ttl));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String key(UUID sessionId) {
        return "ip:trigger:" + sessionId;
    }

    private static void put(Map<String, String> h, String field, Object value) {
        h.put(field, value == null ? "" : value.toString());
    }

    private static String str(Map<Object, Object> h, String field) {
        Object v = h.get(field);
        return v == null || v.toString().isEmpty() ? null : v.toString();
    }

    private static Instant instant(Map<Object, Object> h, String field) {
        String v = str(h, field);
        return v == null ? null : Instant.parse(v);
    }

    private static int integer(Map<Object, Object> h, String field) {
        String v = str(h, field);
        return v == null ? 0 : Integer.parseInt(v);
    }
}

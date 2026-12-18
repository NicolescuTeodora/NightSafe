package ro.nightsafe.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

/**
 * In-memory sliding-window limiter: at most N actions per key in a time window.
 * Protects against spam (reports, SOS, sign-ups) and request floods.
 */
@Component
public class RateLimiter {

    private static final Duration MAX_WINDOW = Duration.ofHours(1);

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    /** Records one action, or fails with 429 if the key already used up its quota. */
    public void check(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        Deque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            dropOlderThan(times, now - window.toMillis());
            if (times.size() >= limit) {
                throw new ResponseStatusException(TOO_MANY_REQUESTS, "Prea multe cereri. Încearcă din nou puțin mai târziu.");
            }
            times.addLast(now);
        }
    }

    /** Frees memory used by keys that have been quiet for a while. */
    @Scheduled(fixedRate = 600_000)
    public void cleanUp() {
        long cutoff = System.currentTimeMillis() - MAX_WINDOW.toMillis();
        hits.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                dropOlderThan(entry.getValue(), cutoff);
                return entry.getValue().isEmpty();
            }
        });
    }

    private static void dropOlderThan(Deque<Long> times, long cutoff) {
        while (!times.isEmpty() && times.peekFirst() < cutoff) {
            times.pollFirst();
        }
    }
}

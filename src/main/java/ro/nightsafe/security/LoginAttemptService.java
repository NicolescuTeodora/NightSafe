package ro.nightsafe.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

/**
 * Brute-force protection: after 5 wrong passwords for the same account and address within 15 minutes,
 * login is blocked for 5 minutes.
 */
@Component
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private record Attempts(int failures, Instant lastFailure, Instant lockedUntil) {
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public void checkNotLocked(String key) {
        Attempts current = attempts.get(key);
        if (current != null && current.lockedUntil() != null && Instant.now().isBefore(current.lockedUntil())) {
            throw new ResponseStatusException(TOO_MANY_REQUESTS,
                    "Prea multe încercări greșite. Încearcă din nou peste câteva minute.");
        }
    }

    public void recordFailure(String key) {
        Instant now = Instant.now();
        attempts.compute(key, (k, current) -> {
            int failures = (current == null || isStale(current, now) ? 0 : current.failures()) + 1;
            Instant lock = failures >= MAX_FAILURES ? now.plus(LOCK_TIME) : null;
            return new Attempts(failures, now, lock);
        });
    }

    public void recordSuccess(String key) {
        attempts.remove(key);
    }

    /** Forgets old failed attempts, so the map does not grow forever. */
    @Scheduled(fixedRate = 600_000)
    public void cleanUp() {
        Instant now = Instant.now();
        attempts.entrySet().removeIf(entry -> isStale(entry.getValue(), now));
    }

    /** Old failures no longer count, and an expired lock is over. */
    private static boolean isStale(Attempts current, Instant now) {
        boolean lockOver = current.lockedUntil() == null || now.isAfter(current.lockedUntil());
        return lockOver && now.isAfter(current.lastFailure().plus(FAILURE_WINDOW));
    }
}

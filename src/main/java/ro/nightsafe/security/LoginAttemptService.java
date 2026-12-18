package ro.nightsafe.security;

import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

/**
 * Brute-force protection: after 5 wrong passwords for the same account and address,
 * login is blocked for 5 minutes.
 */
@Component
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private record Attempts(int failures, Instant lockedUntil) {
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
        attempts.compute(key, (k, current) -> {
            int failures = (current == null || isExpired(current) ? 0 : current.failures()) + 1;
            Instant lock = failures >= MAX_FAILURES ? Instant.now().plus(LOCK_TIME) : null;
            return new Attempts(failures, lock);
        });
    }

    public void recordSuccess(String key) {
        attempts.remove(key);
    }

    private static boolean isExpired(Attempts current) {
        return current.lockedUntil() != null && Instant.now().isAfter(current.lockedUntil());
    }
}

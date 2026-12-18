package ro.nightsafe.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The caller's IP address, used as a key for rate limits.
 */
public final class ClientAddress {

    private ClientAddress() {
    }

    /** X-Forwarded-For is trusted only from a local proxy (e.g. an HTTPS tunnel on the same machine). */
    public static String of(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        String forwarded = request.getHeader("X-Forwarded-For");
        boolean fromLocalProxy = "127.0.0.1".equals(remote) || "0:0:0:0:0:0:0:1".equals(remote);
        if (fromLocalProxy && forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return remote;
    }
}

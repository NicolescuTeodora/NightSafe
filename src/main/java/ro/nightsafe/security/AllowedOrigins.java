package ro.nightsafe.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The browser origins trusted to call the API and open WebSockets.
 */
@Component
public class AllowedOrigins {

    private final Set<String> origins = new HashSet<>();

    public AllowedOrigins(@Value("${nightsafe.base-url}") String baseUrl,
                          @Value("${server.port:8080}") int port,
                          @Value("${nightsafe.security.allowed-origins:}") String extra) {
        origins.add(normalize(baseUrl));
        origins.add("http://localhost:" + port);
        origins.add("http://127.0.0.1:" + port);
        Arrays.stream(extra.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .map(AllowedOrigins::normalize)
                .forEach(origins::add);
    }

    /** True for a trusted origin, or one that matches the host the request was sent to. */
    public boolean isAllowed(String origin, HttpServletRequest request) {
        String normalized = normalize(origin);
        if (origins.contains(normalized)) {
            return true;
        }
        String host = hostOf(normalized);
        return host != null && (host.equalsIgnoreCase(request.getHeader("Host"))
                || host.equalsIgnoreCase(request.getHeader("X-Forwarded-Host")));
    }

    public List<String> asList() {
        return List.copyOf(origins);
    }

    private static String normalize(String origin) {
        String value = origin.trim();
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static String hostOf(String origin) {
        try {
            URI uri = URI.create(origin);
            return uri.getPort() == -1 ? uri.getHost() : uri.getHost() + ":" + uri.getPort();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

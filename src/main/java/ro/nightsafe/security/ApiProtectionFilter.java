package ro.nightsafe.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Guards every /api call: blocks requests that change data from foreign sites (CSRF)
 * and requests with oversized bodies.
 */
@Component
@Order(2)
public class ApiProtectionFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ApiProtectionFilter.class);
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final long MAX_BODY_BYTES = 1_000_000;

    private final AllowedOrigins allowedOrigins;

    public ApiProtectionFilter(AllowedOrigins allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            reject(response, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, "Cererea este prea mare.");
            return;
        }

        // Browsers always send Origin on cross-site writes; a foreign origin means a forged request.
        String origin = request.getHeader("Origin");
        if (WRITE_METHODS.contains(request.getMethod()) && origin != null
                && !allowedOrigins.isAllowed(origin, request)) {
            log.warn("Blocked {} {} from origin {}", request.getMethod(), request.getRequestURI(), origin);
            reject(response, HttpServletResponse.SC_FORBIDDEN, "Cerere respinsă: origine necunoscută.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}

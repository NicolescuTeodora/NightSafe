package ro.nightsafe.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import ro.nightsafe.repository.SesiuneDeplasareRepository;
import ro.nightsafe.service.SesiuneService;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pushes live trip events (position, alert, arrival) to companions.
 * A companion connects to /ws/urmarire?token=... ; only tokens of active trips are accepted.
 */
@Component
public class TrackingWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(TrackingWebSocketHandler.class);

    /** Trip token -> open companion connections. */
    private final Map<String, Set<WebSocketSession>> subscribers = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;
    private final SesiuneDeplasareRepository sesiuni;

    public TrackingWebSocketHandler(ObjectMapper mapper, SesiuneDeplasareRepository sesiuni) {
        this.mapper = mapper;
        this.sesiuni = sesiuni;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession connection) throws Exception {
        String token = tokenOf(connection);
        if (token == null || !isActiveTrip(token)) {
            connection.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        subscribers.computeIfAbsent(token, key -> ConcurrentHashMap.newKeySet()).add(connection);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession connection, CloseStatus status) {
        subscribers.values().forEach(set -> set.remove(connection));
        subscribers.values().removeIf(Set::isEmpty);
    }

    /** The trip ended: its companions get no more events, so their connections are closed. */
    public void closeTrip(String token) {
        Set<WebSocketSession> connections = subscribers.remove(token);
        if (connections == null) {
            return;
        }
        for (WebSocketSession connection : connections) {
            try {
                connection.close(CloseStatus.NORMAL);
            } catch (IOException e) {
                log.debug("WebSocket close failed: {}", e.getMessage());
            }
        }
    }

    /**
     * Sends a JSON event to every companion following the given trip.
     */
    public void publish(String token, Map<String, Object> event) {
        Set<WebSocketSession> connections = subscribers.get(token);
        if (connections == null || connections.isEmpty()) {
            return;
        }
        String json;
        try {
            json = mapper.writeValueAsString(event);
        } catch (IOException e) {
            log.warn("Could not serialize WebSocket event: {}", e.getMessage());
            return;
        }
        for (WebSocketSession connection : connections) {
            if (!connection.isOpen()) {
                continue;
            }
            synchronized (connection) {
                try {
                    connection.sendMessage(new TextMessage(json));
                } catch (IOException e) {
                    log.debug("WebSocket send failed: {}", e.getMessage());
                }
            }
        }
    }

    private boolean isActiveTrip(String token) {
        return sesiuni.findByTokenLink(token)
                .filter(trip -> SesiuneService.ACTIVE_STATES.contains(trip.getStatus()))
                .isPresent();
    }

    private static String tokenOf(WebSocketSession connection) {
        if (connection.getUri() == null) {
            return null;
        }
        return UriComponentsBuilder.fromUri(connection.getUri()).build().getQueryParams().getFirst("token");
    }
}

package ro.nightsafe.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import ro.nightsafe.security.AllowedOrigins;
import ro.nightsafe.websocket.TrackingWebSocketHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final TrackingWebSocketHandler trackingHandler;
    private final AllowedOrigins allowedOrigins;

    public WebSocketConfig(TrackingWebSocketHandler trackingHandler, AllowedOrigins allowedOrigins) {
        this.trackingHandler = trackingHandler;
        this.allowedOrigins = allowedOrigins;
    }

    /** Same-origin connections are always accepted; other sites only if listed as trusted. */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(trackingHandler, "/ws/urmarire")
                .setAllowedOrigins(allowedOrigins.asList().toArray(String[]::new));
    }
}

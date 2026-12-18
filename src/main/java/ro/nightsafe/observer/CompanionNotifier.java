package ro.nightsafe.observer;

import org.springframework.stereotype.Component;
import ro.nightsafe.websocket.TrackingWebSocketHandler;

import java.util.Map;

/**
 * Concrete observer: forwards trip events to the companion's map page over WebSocket.
 */
@Component
public class CompanionNotifier implements TripObserver {

    private final TrackingWebSocketHandler webSocket;

    public CompanionNotifier(TripEventSubject subject, TrackingWebSocketHandler webSocket) {
        this.webSocket = webSocket;
        subject.attach(this);
    }

    @Override
    public void update(TripEvent event) {
        if (event.trip() == null) {
            return; // an SOS outside a trip has no companion
        }
        String token = event.trip().getTokenLink();

        switch (event.type()) {
            case POSITION_UPDATED -> webSocket.publish(token, Map.of(
                    "tip", "pozitie",
                    "lat", event.lat(),
                    "lng", event.lng(),
                    "marcajTimp", event.time().toString()));
            case ALERT_RAISED -> webSocket.publish(token, Map.of(
                    "tip", "alerta",
                    "motiv", event.trigger().name(),
                    "mesaj", event.message()));
            case MARKED_SAFE -> webSocket.publish(token, Map.of("tip", "in_siguranta", "mesaj", event.message()));
            case ARRIVED -> {
                webSocket.publish(token, Map.of("tip", "finalizat", "oraSosire", event.time().toString()));
                webSocket.closeTrip(token);
            }
            case CANCELLED -> {
                webSocket.publish(token, Map.of("tip", "anulat"));
                webSocket.closeTrip(token);
            }
            case STARTED -> {
                // The companion does not have the link yet when the trip starts.
            }
        }
    }
}

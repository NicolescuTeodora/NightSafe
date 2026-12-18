package ro.nightsafe.observer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Concrete observer: writes a one-line audit entry for every trip event except position updates.
 * It shows how a new reaction is added without touching the code that raises the events.
 */
@Component
public class TripActivityLogger implements TripObserver {

    private static final Logger log = LoggerFactory.getLogger(TripActivityLogger.class);

    public TripActivityLogger(TripEventSubject subject) {
        subject.attach(this);
    }

    @Override
    public void update(TripEvent event) {
        if (event.type() == TripEventType.POSITION_UPDATED) {
            return;
        }
        String trip = event.trip() != null ? "trip " + event.trip().getId() : "no trip";
        log.info("[Walk With Me] {} | {} | {}{}", event.type(), event.user().getUsername(), trip,
                event.message() != null ? " | " + event.message() : "");
    }
}

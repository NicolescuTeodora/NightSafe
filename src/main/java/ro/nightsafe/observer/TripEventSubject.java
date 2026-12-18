package ro.nightsafe.observer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subject role: keeps the list of observers and notifies all of them when a trip event occurs.
 * It knows observers only through the {@link TripObserver} interface.
 */
@Component
public class TripEventSubject {

    private static final Logger log = LoggerFactory.getLogger(TripEventSubject.class);

    /** Thread-safe: observers can attach while events are being delivered. */
    private final List<TripObserver> observers = new CopyOnWriteArrayList<>();

    public void attach(TripObserver observer) {
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void detach(TripObserver observer) {
        observers.remove(observer);
    }

    /**
     * Delivers the event to every observer. A failing observer is logged and skipped,
     * so it cannot stop the others from being notified.
     */
    public void notifyObservers(TripEvent event) {
        for (TripObserver observer : observers) {
            try {
                observer.update(event);
            } catch (RuntimeException e) {
                log.warn("Observer {} failed on {}: {}", observer.getClass().getSimpleName(), event.type(), e.getMessage());
            }
        }
    }

    public List<TripObserver> getObservers() {
        return List.copyOf(observers);
    }
}

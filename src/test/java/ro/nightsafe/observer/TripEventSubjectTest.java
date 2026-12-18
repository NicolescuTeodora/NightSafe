package ro.nightsafe.observer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.model.Utilizator;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the Observer mechanics without Spring: attach, notify, detach and fault isolation.
 */
class TripEventSubjectTest {

    /** Test observer that records every event it receives. */
    private static class RecordingObserver implements TripObserver {
        final List<TripEvent> received = new ArrayList<>();

        @Override
        public void update(TripEvent event) {
            received.add(event);
        }
    }

    private TripEventSubject subject;
    private SesiuneDeplasare trip;

    @BeforeEach
    void setUp() {
        subject = new TripEventSubject();
        Utilizator user = new Utilizator();
        user.setUsername("ana");
        trip = new SesiuneDeplasare();
        trip.setUtilizator(user);
        trip.setTokenLink("token");
    }

    @Test
    void everyAttachedObserverIsNotified() {
        RecordingObserver first = new RecordingObserver();
        RecordingObserver second = new RecordingObserver();
        subject.attach(first);
        subject.attach(second);

        subject.notifyObservers(TripEvent.alertRaised(trip.getUtilizator(), trip, "link",
                "ana a anunțat că se simte în pericol.", TipDeclansare.PERICOL_RAPORTAT, 46.77, 23.59));

        assertEquals(1, first.received.size());
        assertEquals(1, second.received.size());
        assertEquals(TripEventType.ALERT_RAISED, first.received.get(0).type());
    }

    @Test
    void detachedObserverIsNoLongerNotified() {
        RecordingObserver observer = new RecordingObserver();
        subject.attach(observer);
        subject.detach(observer);

        subject.notifyObservers(TripEvent.cancelled(trip));

        assertTrue(observer.received.isEmpty());
    }

    @Test
    void attachingTwiceRegistersOnce() {
        RecordingObserver observer = new RecordingObserver();
        subject.attach(observer);
        subject.attach(observer);

        assertEquals(1, subject.getObservers().size());
    }

    @Test
    void failingObserverDoesNotStopTheOthers() {
        RecordingObserver healthy = new RecordingObserver();
        subject.attach(event -> {
            throw new IllegalStateException("e-mail server down");
        });
        subject.attach(healthy);

        subject.notifyObservers(TripEvent.cancelled(trip));

        assertEquals(1, healthy.received.size());
    }
}

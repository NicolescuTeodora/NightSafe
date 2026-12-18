package ro.nightsafe.observer;

/**
 * Observer role: an object that wants to be told about trip events.
 * New reactions (push notifications, SMS, statistics) are added by writing a new observer,
 * without changing the code that produces the events.
 */
public interface TripObserver {

    void update(TripEvent event);
}

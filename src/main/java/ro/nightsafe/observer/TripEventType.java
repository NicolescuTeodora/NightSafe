package ro.nightsafe.observer;

/**
 * Everything that can happen during a Walk With Me trip and may interest an observer.
 */
public enum TripEventType {
    STARTED,
    POSITION_UPDATED,
    ALERT_RAISED,
    MARKED_SAFE,
    ARRIVED,
    CANCELLED
}

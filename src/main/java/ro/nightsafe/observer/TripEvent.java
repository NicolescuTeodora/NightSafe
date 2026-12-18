package ro.nightsafe.observer;

import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.model.Utilizator;

import java.time.LocalDateTime;

/**
 * What happened during a trip; sent by the subject to every observer ("push" Observer).
 * trip and trackingLink are null for an SOS pressed outside a trip.
 */
public record TripEvent(TripEventType type, Utilizator user, SesiuneDeplasare trip, String trackingLink,
                        String message, TipDeclansare trigger, Double lat, Double lng,
                        LocalDateTime time, boolean notifyContacts) {

    public static TripEvent started(SesiuneDeplasare trip, String link, boolean notifyContacts) {
        return new TripEvent(TripEventType.STARTED, trip.getUtilizator(), trip, link,
                null, null, trip.getLatPlecare(), trip.getLongPlecare(), trip.getOraPlecare(), notifyContacts);
    }

    public static TripEvent positionUpdated(SesiuneDeplasare trip, double lat, double lng, LocalDateTime time) {
        return new TripEvent(TripEventType.POSITION_UPDATED, trip.getUtilizator(), trip, null,
                null, null, lat, lng, time, false);
    }

    public static TripEvent alertRaised(Utilizator user, SesiuneDeplasare trip, String link, String message,
                                        TipDeclansare trigger, Double lat, Double lng) {
        return new TripEvent(TripEventType.ALERT_RAISED, user, trip, link,
                message, trigger, lat, lng, LocalDateTime.now(), false);
    }

    public static TripEvent markedSafe(SesiuneDeplasare trip, String link, String message) {
        return new TripEvent(TripEventType.MARKED_SAFE, trip.getUtilizator(), trip, link,
                message, null, null, null, LocalDateTime.now(), false);
    }

    public static TripEvent arrived(SesiuneDeplasare trip) {
        return new TripEvent(TripEventType.ARRIVED, trip.getUtilizator(), trip, null,
                null, null, trip.getLatDestinatie(), trip.getLongDestinatie(), trip.getOraRealaSosire(), false);
    }

    public static TripEvent cancelled(SesiuneDeplasare trip) {
        return new TripEvent(TripEventType.CANCELLED, trip.getUtilizator(), trip, null,
                null, null, null, null, LocalDateTime.now(), false);
    }
}

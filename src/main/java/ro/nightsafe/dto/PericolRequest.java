package ro.nightsafe.dto;

/**
 * Sent when the pedestrian reports feeling unsafe during a trip.
 * The reason and the position are optional.
 */
public record PericolRequest(String mesaj, Double lat, Double lng) {
}

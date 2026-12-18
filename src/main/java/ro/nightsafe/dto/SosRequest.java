package ro.nightsafe.dto;

/**
 * Position sent when SOS is pressed (may be null if unknown).
 */
public record SosRequest(Double lat, Double lng) {
}

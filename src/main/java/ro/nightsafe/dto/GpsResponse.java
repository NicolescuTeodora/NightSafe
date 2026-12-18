package ro.nightsafe.dto;

import ro.nightsafe.model.StatusSesiune;

import java.time.LocalDateTime;

/**
 * Trip state returned after each position update.
 */
public record GpsResponse(StatusSesiune status, String ultimaAlerta, LocalDateTime oraEstimataSosire) {
}

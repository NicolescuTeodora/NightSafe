package ro.nightsafe.dto;

import ro.nightsafe.model.TipLocatie;

import java.time.LocalTime;

/**
 * Safe haven with its current open state and distance from the user.
 */
public record RefugiuDto(Long id, String numeLocatie, TipLocatie tipLocatie, String adresa, boolean esteNonStop,
                         LocalTime oraDeschidere, LocalTime oraInchidere, String telefonContact,
                         double latitudine, double longitudine, boolean deschisAcum,
                         boolean dinGoogle, Double distantaMetri) {
}

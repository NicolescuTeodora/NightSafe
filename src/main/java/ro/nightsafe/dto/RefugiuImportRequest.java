package ro.nightsafe.dto;

import ro.nightsafe.model.TipLocatie;

import java.time.LocalTime;

/**
 * Safe haven imported from Google Places.
 */
public record RefugiuImportRequest(String googlePlaceId, String numeLocatie, TipLocatie tipLocatie, String adresa,
                                   Boolean esteNonStop, LocalTime oraDeschidere, LocalTime oraInchidere,
                                   String telefonContact, Double latitudine, Double longitudine) {
}

package ro.nightsafe.dto;

import ro.nightsafe.model.TipLocatie;

import java.time.LocalTime;

/**
 * Safe haven created or edited by the administrator.
 */
public record RefugiuRequest(String numeLocatie, TipLocatie tipLocatie, String adresa, Boolean esteNonStop,
                             LocalTime oraDeschidere, LocalTime oraInchidere, String telefonContact,
                             Double latitudine, Double longitudine) {
}

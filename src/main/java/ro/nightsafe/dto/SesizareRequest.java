package ro.nightsafe.dto;

/**
 * New hazard report: the place and the user's own description of why it is unsafe.
 */
public record SesizareRequest(String descriere, Double latitudine, Double longitudine) {
}

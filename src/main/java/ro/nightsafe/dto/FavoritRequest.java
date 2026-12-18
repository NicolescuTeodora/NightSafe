package ro.nightsafe.dto;

/**
 * New favourite place.
 */
public record FavoritRequest(String eticheta, String adresa, Double latitudine, Double longitudine) {
}

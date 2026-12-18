package ro.nightsafe.dto;

/**
 * Sign-up form.
 */
public record RegisterRequest(String username, String email, String parola, String telefon) {
}

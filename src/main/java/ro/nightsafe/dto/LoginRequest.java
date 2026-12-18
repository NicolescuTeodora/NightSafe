package ro.nightsafe.dto;

/**
 * Login form; "login" is either the e-mail or the username.
 */
public record LoginRequest(String login, String parola) {
}

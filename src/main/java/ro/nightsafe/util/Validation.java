package ro.nightsafe.util;

import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.Coord;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Server-side checks for user input. Every check fails with 400 and a message for the user.
 */
public final class Validation {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]{2,}");
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9 ()-]{6,20}");
    private static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt ignores anything longer

    private Validation() {
    }

    public static String username(String value) {
        if (value == null || !USERNAME.matcher(value.trim()).matches()) {
            throw invalid("Username-ul trebuie să aibă 3–30 de caractere: litere, cifre, punct, minus sau _.");
        }
        return value.trim();
    }

    public static String email(String value) {
        if (value == null || value.length() > 254 || !EMAIL.matcher(value.trim()).matches()) {
            throw invalid("Adresa de e-mail nu este validă.");
        }
        return value.trim().toLowerCase();
    }

    /** Optional e-mail: blank becomes null. */
    public static String optionalEmail(String value) {
        return isBlank(value) ? null : email(value);
    }

    /** Optional phone number: blank becomes null. */
    public static String optionalPhone(String value) {
        if (isBlank(value)) {
            return null;
        }
        if (!PHONE.matcher(value.trim()).matches()) {
            throw invalid("Numărul de telefon nu este valid.");
        }
        return value.trim();
    }

    public static void password(String value) {
        if (value == null || value.length() < MIN_PASSWORD
                || !value.chars().anyMatch(Character::isLetter) || !value.chars().anyMatch(Character::isDigit)) {
            throw invalid("Parola trebuie să aibă cel puțin 8 caractere, cu litere și cifre.");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw invalid("Parola este prea lungă.");
        }
    }

    /** Required text, trimmed, at most max characters. */
    public static String text(String value, int max, String label) {
        if (isBlank(value)) {
            throw invalid("Completează " + label + ".");
        }
        return optionalText(value, max, label);
    }

    /** Optional text: blank becomes null, longer than max is rejected. */
    public static String optionalText(String value, int max, String label) {
        if (isBlank(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw invalid("Textul pentru " + label + " poate avea cel mult " + max + " de caractere.");
        }
        return trimmed;
    }

    public static void position(Double lat, Double lng) {
        if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180
                || lat.isNaN() || lng.isNaN()) {
            throw invalid("Poziția nu este validă.");
        }
    }

    /** Optional position: both null is fine, otherwise it must be valid. */
    public static void optionalPosition(Double lat, Double lng) {
        if (lat != null || lng != null) {
            position(lat, lng);
        }
    }

    public static void route(List<Coord> route, int maxPoints) {
        if (route == null) {
            return;
        }
        if (route.size() > maxPoints) {
            throw invalid("Traseul are prea multe puncte.");
        }
        route.forEach(point -> position(point.lat(), point.lng()));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(BAD_REQUEST, message);
    }
}

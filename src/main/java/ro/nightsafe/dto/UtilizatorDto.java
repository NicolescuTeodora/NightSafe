package ro.nightsafe.dto;

import ro.nightsafe.model.Rol;
import ro.nightsafe.model.Utilizator;

/**
 * Public view of a user (without the password hash).
 */
public record UtilizatorDto(Long id, String username, String email, String telefon, Rol rol) {
    public static UtilizatorDto from(Utilizator u) {
        return new UtilizatorDto(u.getId(), u.getUsername(), u.getEmail(), u.getTelefon(), u.getRol());
    }
}

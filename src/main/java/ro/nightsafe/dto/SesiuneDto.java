package ro.nightsafe.dto;

import ro.nightsafe.model.StatusSesiune;
import ro.nightsafe.model.TipTraseu;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A trip as seen by its owner.
 */
public record SesiuneDto(Long id, String link, StatusSesiune status, TipTraseu tipTraseu, String numeDestinatie,
                         double latDestinatie, double longDestinatie, LocalDateTime oraPlecare,
                         LocalDateTime oraEstimataSosire, LocalDateTime oraRealaSosire,
                         List<Coord> traseu, String ultimaAlerta) {
}

package ro.nightsafe.dto;

import ro.nightsafe.model.StatusSesiune;
import ro.nightsafe.model.TipTraseu;

import java.time.LocalDateTime;
import java.util.List;

/**
 * What the companion sees when opening the tracking link.
 */
public record UrmarireDto(String pieton, String telefonPieton, StatusSesiune status, TipTraseu tipTraseu,
                          String numeDestinatie, double latPlecare, double longPlecare,
                          double latDestinatie, double longDestinatie,
                          LocalDateTime oraPlecare, LocalDateTime oraEstimataSosire,
                          List<Coord> traseu, List<Coord> puncte, String ultimaAlerta) {
}

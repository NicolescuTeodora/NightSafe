package ro.nightsafe.dto;

import ro.nightsafe.model.TipTraseu;

import java.util.List;

/**
 * Data needed to start a Walk With Me trip.
 */
public record StartSesiuneRequest(Double latPlecare, Double longPlecare, Double latDestinatie, Double longDestinatie,
                                  String numeDestinatie, TipTraseu tipTraseu, Integer durataEstimataSec,
                                  List<Coord> traseu, Boolean trimiteContactelor) {
}

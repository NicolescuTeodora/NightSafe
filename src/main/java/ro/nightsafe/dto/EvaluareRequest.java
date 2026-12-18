package ro.nightsafe.dto;

import java.util.List;

/**
 * Candidate routes to be scored by SafeRoute.
 */
public record EvaluareRequest(List<List<Coord>> rute) {
}

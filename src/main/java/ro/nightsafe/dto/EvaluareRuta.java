package ro.nightsafe.dto;

/**
 * SafeRoute score of one candidate route.
 */
public record EvaluareRuta(int index, double distantaMetri, int nrPericole, int nrStalpiArsi,
                           int nrRefugiiAproape, double scor, int indiceSiguranta) {
}

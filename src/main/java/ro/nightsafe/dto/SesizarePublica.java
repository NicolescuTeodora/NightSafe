package ro.nightsafe.dto;

import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.TipPericol;

import java.time.LocalDateTime;

/**
 * Hazard as shown on the public map (no reporter details).
 */
public record SesizarePublica(Long id, TipPericol tipPericol, String descriere, Double latitudine,
                              Double longitudine, LocalDateTime dataRaportarii) {
    public static SesizarePublica from(SesizarePericol s) {
        return new SesizarePublica(s.getId(), s.getTipPericol(), s.getDescriere(),
                s.getLatitudine(), s.getLongitudine(), s.getDataRaportarii());
    }
}

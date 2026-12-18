package ro.nightsafe.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.nightsafe.model.AlertaSos;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.model.SursaSesizare;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.model.TipPericol;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.AlertaSosRepository;
import ro.nightsafe.repository.SesizarePericolRepository;
import ro.nightsafe.util.GeoUtil;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Turns repeated danger alerts in the same area into a suggested unsafe place for the administrator.
 */
@Service
public class UnsafeZoneService {

    /** Alerts that say something about the place itself (not a late arrival or a long stop). */
    public static final Set<TipDeclansare> PLACE_ALERTS = EnumSet.of(TipDeclansare.PERICOL_RAPORTAT, TipDeclansare.MANUAL_SOS);

    private static final double ZONE_RADIUS_METERS = 150;
    private static final double KNOWN_PLACE_RADIUS_METERS = 100;
    private static final int MIN_ALERTS = 2;
    private static final int LOOKBACK_DAYS = 30;

    private final AlertaSosRepository alerte;
    private final SesizarePericolRepository sesizari;

    public UnsafeZoneService(AlertaSosRepository alerte, SesizarePericolRepository sesizari) {
        this.alerte = alerte;
        this.sesizari = sesizari;
    }

    /**
     * Called for a new alert. Runs in its own transaction: the alert that triggered it is not committed
     * yet (so it is counted separately), and a failure here can never undo that alert.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registerAlert(Utilizator user, double lat, double lng) {
        long earlierAlerts = alerte
                .findByTipDeclansareInAndTimestampDeclansareAfter(PLACE_ALERTS, LocalDateTime.now().minusDays(LOOKBACK_DAYS))
                .stream()
                .filter(alert -> isNear(alert, lat, lng))
                .count();
        long alertsInZone = earlierAlerts + 1;
        if (alertsInZone < MIN_ALERTS || isAlreadyKnown(lat, lng)) {
            return;
        }

        SesizarePericol suggestion = new SesizarePericol();
        suggestion.setUtilizator(user);
        suggestion.setTipPericol(TipPericol.LOC_NESIGUR);
        suggestion.setDescriere("Detectat automat: " + alertsInZone + " alerte de pericol în ultimele "
                + LOOKBACK_DAYS + " de zile în această zonă. Verifică locul.");
        suggestion.setLatitudine(lat);
        suggestion.setLongitudine(lng);
        suggestion.setStatusModerare(StatusModerare.IN_ASTEPTARE);
        suggestion.setSursa(SursaSesizare.ALERTE_REPETATE);
        sesizari.save(suggestion);
    }

    private static boolean isNear(AlertaSos alert, double lat, double lng) {
        return alert.getLatitudine() != null && alert.getLongitudine() != null
                && GeoUtil.distance(alert.getLatitudine(), alert.getLongitudine(), lat, lng) <= ZONE_RADIUS_METERS;
    }

    /** Any report nearby, rejected ones included: the administrator already decided about that place. */
    private boolean isAlreadyKnown(double lat, double lng) {
        return sesizari.findAll().stream().anyMatch(report ->
                GeoUtil.distance(report.getLatitudine(), report.getLongitudine(), lat, lng) <= KNOWN_PLACE_RADIUS_METERS);
    }
}

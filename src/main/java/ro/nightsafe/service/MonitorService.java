package ro.nightsafe.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.nightsafe.model.PunctGps;
import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.repository.AlertaSosRepository;
import ro.nightsafe.repository.PunctGpsRepository;
import ro.nightsafe.repository.SesiuneDeplasareRepository;
import ro.nightsafe.util.GeoUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Every 15 s checks active trips and raises automatic alerts (prolonged stop, missed ETA),
 * each at most once per trip. Trips left open long after their ETA are closed.
 */
@Service
public class MonitorService {

    private static final Logger log = LoggerFactory.getLogger(MonitorService.class);

    /** Movements below this distance are treated as GPS noise. */
    private static final double MOVEMENT_THRESHOLD_METERS = 30;

    private final SesiuneDeplasareRepository sesiuni;
    private final PunctGpsRepository puncte;
    private final AlertaSosRepository alerte;
    private final SesiuneService sesiuneService;

    @Value("${nightsafe.monitor.stop-minutes:3}")
    private long stopMinutes;

    @Value("${nightsafe.monitor.eta-tolerance-minutes:2}")
    private long etaToleranceMinutes;

    @Value("${nightsafe.monitor.expire-after-eta-hours:2}")
    private long expireAfterEtaHours;

    public MonitorService(SesiuneDeplasareRepository sesiuni, PunctGpsRepository puncte,
                          AlertaSosRepository alerte, SesiuneService sesiuneService) {
        this.sesiuni = sesiuni;
        this.puncte = puncte;
        this.alerte = alerte;
        this.sesiuneService = sesiuneService;
    }

    @Scheduled(fixedDelay = 15_000, initialDelay = 15_000)
    @Transactional
    public void checkActiveTrips() {
        LocalDateTime now = LocalDateTime.now();
        for (SesiuneDeplasare trip : sesiuni.findByStatusIn(SesiuneService.ACTIVE_STATES)) {
            if (now.isAfter(trip.getOraEstimataSosire().plusHours(expireAfterEtaHours))) {
                log.info("Trip {} expired", trip.getId());
                sesiuneService.expire(trip);
                continue;
            }

            Optional<PunctGps> last = puncte.findFirstBySesiuneIdOrderByMarcajTimpDesc(trip.getId());
            Double lat = last.map(PunctGps::getLatitudine).orElse(trip.getLatPlecare());
            Double lng = last.map(PunctGps::getLongitudine).orElse(trip.getLongPlecare());

            if (isLate(trip, now) && notYetRaised(trip, TipDeclansare.DEPASIRE_ETA)) {
                log.info("ETA exceeded for trip {}", trip.getId());
                sesiuneService.raiseAlert(trip, TipDeclansare.DEPASIRE_ETA, lat, lng);
            }
            if (isStopped(trip, last, now) && notYetRaised(trip, TipDeclansare.OPRIRE_PRELUNGITA)) {
                log.info("Prolonged stop for trip {}", trip.getId());
                sesiuneService.raiseAlert(trip, TipDeclansare.OPRIRE_PRELUNGITA, lat, lng);
            }
        }
    }

    private boolean notYetRaised(SesiuneDeplasare trip, TipDeclansare trigger) {
        return !alerte.existsBySesiuneIdAndTipDeclansare(trip.getId(), trigger);
    }

    private boolean isLate(SesiuneDeplasare trip, LocalDateTime now) {
        return now.isAfter(trip.getOraEstimataSosire().plusMinutes(etaToleranceMinutes));
    }

    private boolean isStopped(SesiuneDeplasare trip, Optional<PunctGps> last, LocalDateTime now) {
        LocalDateTime windowStart = now.minusMinutes(stopMinutes);
        if (trip.getOraPlecare().isAfter(windowStart)) {
            return false;
        }
        if (last.isEmpty() || last.get().getMarcajTimp().isBefore(windowStart)) {
            return true;
        }
        PunctGps latest = last.get();
        List<PunctGps> recent = puncte.findBySesiuneIdAndMarcajTimpAfterOrderByMarcajTimpAsc(trip.getId(), windowStart);
        return recent.stream().allMatch(p -> GeoUtil.distance(p.getLatitudine(), p.getLongitudine(),
                latest.getLatitudine(), latest.getLongitudine()) < MOVEMENT_THRESHOLD_METERS);
    }
}

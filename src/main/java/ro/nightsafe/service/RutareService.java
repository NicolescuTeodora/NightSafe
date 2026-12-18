package ro.nightsafe.service;

import org.springframework.stereotype.Service;
import ro.nightsafe.dto.Coord;
import ro.nightsafe.dto.EvaluareRuta;
import ro.nightsafe.model.PunctRefugiu;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.model.TipPericol;
import ro.nightsafe.repository.PunctRefugiuRepository;
import ro.nightsafe.repository.SesizarePericolRepository;
import ro.nightsafe.util.GeoUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * SafeRoute scoring. Each candidate route gets a cost in meters; the lowest cost wins:
 * length + 400 per approved hazard within 50 m (+400 more if unlit) - 50 per nearby safe haven (max 5).
 */
@Service
public class RutareService {

    private static final double HAZARD_RADIUS_METERS = 50;
    private static final double HAVEN_RADIUS_METERS = 100;
    private static final double HAZARD_PENALTY = 400;
    private static final double DARKNESS_PENALTY = 400;
    private static final double HAVEN_BONUS = 50;
    private static final int MAX_COUNTED_HAVENS = 5;

    private final SesizarePericolRepository sesizari;
    private final PunctRefugiuRepository refugii;

    public RutareService(SesizarePericolRepository sesizari, PunctRefugiuRepository refugii) {
        this.sesizari = sesizari;
        this.refugii = refugii;
    }

    public List<EvaluareRuta> score(List<List<Coord>> routes) {
        List<SesizarePericol> hazards = sesizari.findByStatusModerareOrderByDataRaportariiDesc(StatusModerare.APROBAT);
        List<PunctRefugiu> havens = refugii.findAll();

        List<EvaluareRuta> result = new ArrayList<>();
        for (int i = 0; i < routes.size(); i++) {
            List<Coord> route = routes.get(i);
            double length = GeoUtil.length(route);

            int hazardCount = 0;
            int unlitCount = 0;
            for (SesizarePericol hazard : hazards) {
                if (GeoUtil.distanceToPath(hazard.getLatitudine(), hazard.getLongitudine(), route) <= HAZARD_RADIUS_METERS) {
                    hazardCount++;
                    if (isUnlit(hazard.getTipPericol())) {
                        unlitCount++;
                    }
                }
            }

            int havenCount = 0;
            for (PunctRefugiu haven : havens) {
                if (GeoUtil.distanceToPath(haven.getLatitudine(), haven.getLongitudine(), route) <= HAVEN_RADIUS_METERS) {
                    havenCount++;
                }
            }

            double cost = length
                    + hazardCount * HAZARD_PENALTY
                    + unlitCount * DARKNESS_PENALTY
                    - Math.min(havenCount, MAX_COUNTED_HAVENS) * HAVEN_BONUS;
            int safetyIndex = clamp(80 - hazardCount * 20 - unlitCount * 10 + Math.min(havenCount, 4) * 5);

            result.add(new EvaluareRuta(i, Math.round(length), hazardCount, unlitCount, havenCount,
                    Math.round(cost), safetyIndex));
        }
        return result;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private static boolean isUnlit(TipPericol type) {
        return type == TipPericol.STALP_ARS || type == TipPericol.ZONA_NELUMINATA;
    }
}

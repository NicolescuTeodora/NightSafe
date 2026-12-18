package ro.nightsafe.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.SesizareRequest;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.model.SursaSesizare;
import ro.nightsafe.model.TipPericol;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.SesizarePericolRepository;
import ro.nightsafe.util.Validation;

import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Hazard reports and their moderation.
 */
@Service
public class SesizareService {

    private static final int MIN_DESCRIPTION_LENGTH = 5;

    private final SesizarePericolRepository sesizari;

    public SesizareService(SesizarePericolRepository sesizari) {
        this.sesizari = sesizari;
    }

    /** One place reported from the map. */
    public SesizarePericol report(Utilizator user, SesizareRequest request) {
        return sesizari.save(newReport(user, request, SursaSesizare.UTILIZATOR));
    }

    /**
     * Places marked by a new user at sign-up. All are validated before any is saved.
     */
    @Transactional
    public int reportMany(Utilizator user, List<SesizareRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Marchează cel puțin un loc pe hartă.");
        }
        List<SesizarePericol> reports = requests.stream()
                .map(request -> newReport(user, request, SursaSesizare.INREGISTRARE))
                .toList();
        sesizari.saveAll(reports);
        return reports.size();
    }

    /** Validates a report and builds it, waiting for moderation. */
    private SesizarePericol newReport(Utilizator user, SesizareRequest request, SursaSesizare source) {
        if (request == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Sesizare incompletă.");
        }
        Validation.position(request.latitudine(), request.longitudine());
        String description = Validation.text(request.descriere(), 500, "descrierea");
        if (description.length() < MIN_DESCRIPTION_LENGTH) {
            throw new ResponseStatusException(BAD_REQUEST, "Scrie pe scurt de ce locul nu e sigur.");
        }

        SesizarePericol report = new SesizarePericol();
        report.setUtilizator(user);
        report.setTipPericol(TipPericol.LOC_NESIGUR);
        report.setDescriere(description);
        report.setLatitudine(request.latitudine());
        report.setLongitudine(request.longitudine());
        report.setStatusModerare(StatusModerare.IN_ASTEPTARE);
        report.setSursa(source);
        return report;
    }

    /**
     * Hazards visible on the public map.
     */
    public List<SesizarePericol> approved() {
        return sesizari.findByStatusModerareOrderByDataRaportariiDesc(StatusModerare.APROBAT);
    }

    public List<SesizarePericol> findAll(StatusModerare status) {
        return status == null
                ? sesizari.findAllByOrderByDataRaportariiDesc()
                : sesizari.findByStatusModerareOrderByDataRaportariiDesc(status);
    }

    public SesizarePericol changeStatus(Long id, StatusModerare status) {
        SesizarePericol report = sesizari.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Sesizarea nu există."));
        report.setStatusModerare(status);
        return sesizari.save(report);
    }

    public void delete(Long id) {
        sesizari.deleteById(id);
    }
}

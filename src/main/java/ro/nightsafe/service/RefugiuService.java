package ro.nightsafe.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.ImportRezultat;
import ro.nightsafe.dto.RefugiuDto;
import ro.nightsafe.dto.RefugiuImportRequest;
import ro.nightsafe.dto.RefugiuRequest;
import ro.nightsafe.model.PunctRefugiu;
import ro.nightsafe.repository.PunctRefugiuRepository;
import ro.nightsafe.util.GeoUtil;
import ro.nightsafe.util.Validation;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Safe havens: open-now filtering, manual administration and import from Google Places.
 */
@Service
public class RefugiuService {

    private static final int MAX_NAME = 150;
    private static final int MAX_ADDRESS = 255;
    private static final int MAX_IMPORT = 2000;

    private final PunctRefugiuRepository refugii;

    public RefugiuService(PunctRefugiuRepository refugii) {
        this.refugii = refugii;
    }

    /**
     * Safe havens sorted by distance from the given point (when provided).
     */
    public List<RefugiuDto> list(boolean openNowOnly, Double lat, Double lng) {
        LocalTime now = LocalTime.now();
        return refugii.findAll().stream()
                .map(haven -> toDto(haven, now, lat, lng))
                .filter(dto -> !openNowOnly || dto.deschisAcum())
                .sorted(Comparator.comparingDouble((RefugiuDto dto) -> dto.distantaMetri() == null ? 0 : dto.distantaMetri()))
                .toList();
    }

    public PunctRefugiu create(RefugiuRequest request) {
        PunctRefugiu haven = new PunctRefugiu();
        apply(request, haven);
        return refugii.save(haven);
    }

    public PunctRefugiu update(Long id, RefugiuRequest request) {
        PunctRefugiu haven = refugii.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Punctul de refugiu nu există."));
        apply(request, haven);
        return refugii.save(haven);
    }

    public void delete(Long id) {
        refugii.deleteById(id);
    }

    public long importedCount() {
        return refugii.countByGooglePlaceIdIsNotNull();
    }

    /**
     * Inserts or updates places imported from Google Places, matched by their Google place id.
     */
    @Transactional
    public ImportRezultat importFromGoogle(List<RefugiuImportRequest> places) {
        if (places.size() > MAX_IMPORT) {
            throw new ResponseStatusException(BAD_REQUEST, "Prea multe locuri într-un singur import.");
        }
        int added = 0;
        int updated = 0;
        for (RefugiuImportRequest place : places) {
            if (!isImportable(place)) {
                continue;
            }
            PunctRefugiu haven = refugii.findByGooglePlaceId(place.googlePlaceId()).orElse(null);
            if (haven == null) {
                haven = new PunctRefugiu();
                haven.setGooglePlaceId(place.googlePlaceId());
                added++;
            } else {
                updated++;
            }
            boolean nonStop = place.esteNonStop() == null || place.esteNonStop()
                    || place.oraDeschidere() == null || place.oraInchidere() == null;
            haven.setNumeLocatie(truncate(place.numeLocatie(), MAX_NAME));
            haven.setTipLocatie(place.tipLocatie());
            haven.setAdresa(truncate(place.adresa(), MAX_ADDRESS));
            haven.setTelefonContact(truncate(place.telefonContact(), 30));
            haven.setEsteNonStop(nonStop);
            haven.setOraDeschidere(nonStop ? null : place.oraDeschidere());
            haven.setOraInchidere(nonStop ? null : place.oraInchidere());
            haven.setLatitudine(place.latitudine());
            haven.setLongitudine(place.longitudine());
            refugii.save(haven);
        }
        return new ImportRezultat(added, updated);
    }

    private void apply(RefugiuRequest request, PunctRefugiu haven) {
        String name = Validation.text(request.numeLocatie(), MAX_NAME, "numele");
        String address = Validation.optionalText(request.adresa(), MAX_ADDRESS, "adresă");
        String phone = Validation.optionalPhone(request.telefonContact());
        if (request.tipLocatie() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Alege tipul locului.");
        }
        Validation.position(request.latitudine(), request.longitudine());
        boolean nonStop = request.esteNonStop() == null || request.esteNonStop();
        if (!nonStop && (request.oraDeschidere() == null || request.oraInchidere() == null)) {
            throw new ResponseStatusException(BAD_REQUEST, "Pentru un loc care nu e non-stop completează programul.");
        }
        haven.setNumeLocatie(name);
        haven.setTipLocatie(request.tipLocatie());
        haven.setAdresa(address);
        haven.setEsteNonStop(nonStop);
        haven.setOraDeschidere(nonStop ? null : request.oraDeschidere());
        haven.setOraInchidere(nonStop ? null : request.oraInchidere());
        haven.setTelefonContact(phone);
        haven.setLatitudine(request.latitudine());
        haven.setLongitudine(request.longitudine());
    }

    private static boolean isImportable(RefugiuImportRequest place) {
        Double lat = place.latitudine();
        Double lng = place.longitudine();
        return place.googlePlaceId() != null && place.googlePlaceId().length() <= 255
                && place.numeLocatie() != null && !place.numeLocatie().isBlank()
                && place.tipLocatie() != null
                && lat != null && lng != null && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private static RefugiuDto toDto(PunctRefugiu haven, LocalTime now, Double lat, Double lng) {
        Double distance = (lat == null || lng == null)
                ? null
                : (double) Math.round(GeoUtil.distance(lat, lng, haven.getLatitudine(), haven.getLongitudine()));
        return new RefugiuDto(haven.getId(), haven.getNumeLocatie(), haven.getTipLocatie(), haven.getAdresa(),
                Boolean.TRUE.equals(haven.getEsteNonStop()), haven.getOraDeschidere(), haven.getOraInchidere(),
                haven.getTelefonContact(), haven.getLatitudine(), haven.getLongitudine(),
                haven.esteDeschisLa(now), haven.getGooglePlaceId() != null, distance);
    }
}

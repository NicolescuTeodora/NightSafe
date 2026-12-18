package ro.nightsafe.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.Coord;
import ro.nightsafe.dto.GpsRequest;
import ro.nightsafe.dto.GpsResponse;
import ro.nightsafe.dto.PericolRequest;
import ro.nightsafe.dto.SesiuneDto;
import ro.nightsafe.dto.StartSesiuneRequest;
import ro.nightsafe.dto.UrmarireDto;
import ro.nightsafe.model.AlertaSos;
import ro.nightsafe.model.PunctGps;
import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.StatusSesiune;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.model.TipTraseu;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.observer.TripEvent;
import ro.nightsafe.observer.TripEventSubject;
import ro.nightsafe.repository.AlertaSosRepository;
import ro.nightsafe.repository.PunctGpsRepository;
import ro.nightsafe.repository.SesiuneDeplasareRepository;
import ro.nightsafe.util.GeoUtil;
import ro.nightsafe.util.Validation;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.GONE;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Walk With Me: trip lifecycle, GPS updates, alerts and SOS.
 * Reactions (companion page, e-mails, log) are not here: they observe TripEventSubject.
 */
@Service
public class SesiuneService {

    public static final Set<StatusSesiune> ACTIVE_STATES =
            EnumSet.of(StatusSesiune.IN_DESFASURARE, StatusSesiune.ALERTA_EMISA);

    private static final int DEFAULT_TRIP_SECONDS = 900;
    private static final int MIN_TRIP_SECONDS = 60;
    private static final int MAX_TRIP_SECONDS = 6 * 3600;
    private static final int MAX_ROUTE_POINTS = 2000;
    private static final int MAX_STORED_ROUTE_POINTS = 400;
    private static final int TOKEN_BYTES = 32;
    private static final int MAX_NOTE_LENGTH = 200;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final SesiuneDeplasareRepository sesiuni;
    private final PunctGpsRepository puncte;
    private final AlertaSosRepository alerte;
    private final TripEventSubject events;
    private final ObjectMapper mapper;
    private final SecureRandom random = new SecureRandom();

    @Value("${nightsafe.base-url}")
    private String baseUrl;

    @Value("${nightsafe.monitor.arrival-radius-meters:40}")
    private double arrivalRadiusMeters;

    public SesiuneService(SesiuneDeplasareRepository sesiuni, PunctGpsRepository puncte,
                          AlertaSosRepository alerte, TripEventSubject events, ObjectMapper mapper) {
        this.sesiuni = sesiuni;
        this.puncte = puncte;
        this.alerte = alerte;
        this.events = events;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ start

    @Transactional
    public SesiuneDeplasare start(Utilizator user, StartSesiuneRequest request) {
        Validation.position(request.latPlecare(), request.longPlecare());
        Validation.position(request.latDestinatie(), request.longDestinatie());
        Validation.route(request.traseu(), MAX_ROUTE_POINTS);
        String destination = Validation.optionalText(request.numeDestinatie(), 100, "destinație");

        // Only one active trip per user: an unfinished previous trip is cancelled.
        findActive(user).ifPresent(previous -> {
            previous.setStatus(StatusSesiune.ANULAT);
            previous.setOraRealaSosire(LocalDateTime.now());
            events.notifyObservers(TripEvent.cancelled(previous));
        });

        LocalDateTime now = LocalDateTime.now();
        int durationSeconds = request.durataEstimataSec() == null ? DEFAULT_TRIP_SECONDS : request.durataEstimataSec();
        durationSeconds = Math.min(MAX_TRIP_SECONDS, Math.max(MIN_TRIP_SECONDS, durationSeconds));

        SesiuneDeplasare trip = new SesiuneDeplasare();
        trip.setUtilizator(user);
        trip.setTokenLink(newToken());
        trip.setLatPlecare(request.latPlecare());
        trip.setLongPlecare(request.longPlecare());
        trip.setLatDestinatie(request.latDestinatie());
        trip.setLongDestinatie(request.longDestinatie());
        trip.setNumeDestinatie(destination);
        trip.setTipTraseu(request.tipTraseu() == null ? TipTraseu.SAFEROUTE : request.tipTraseu());
        trip.setTraseu(writeRoute(request.traseu()));
        trip.setOraPlecare(now);
        trip.setOraEstimataSosire(now.plusSeconds(durationSeconds));
        trip.setStatus(StatusSesiune.IN_DESFASURARE);
        sesiuni.save(trip);

        addPoint(trip, request.latPlecare(), request.longPlecare());

        boolean notifyContacts = Boolean.TRUE.equals(request.trimiteContactelor());
        events.notifyObservers(TripEvent.started(trip, trackingLink(trip), notifyContacts));
        return trip;
    }

    // ------------------------------------------------------------------ GPS updates

    @Transactional
    public GpsResponse updatePosition(Utilizator user, Long tripId, GpsRequest request) {
        SesiuneDeplasare trip = findOwned(user, tripId);
        Validation.position(request.lat(), request.lng());

        if (ACTIVE_STATES.contains(trip.getStatus())) {
            PunctGps point = addPoint(trip, request.lat(), request.lng());
            events.notifyObservers(
                    TripEvent.positionUpdated(trip, request.lat(), request.lng(), point.getMarcajTimp()));

            double toDestination = GeoUtil.distance(request.lat(), request.lng(),
                    trip.getLatDestinatie(), trip.getLongDestinatie());
            if (toDestination <= arrivalRadiusMeters) {
                close(trip);
            }
        }
        return new GpsResponse(trip.getStatus(), lastAlertMessage(trip), trip.getOraEstimataSosire());
    }

    // ------------------------------------------------------------------ end of trip

    @Transactional
    public SesiuneDeplasare finish(Utilizator user, Long tripId) {
        SesiuneDeplasare trip = findOwned(user, tripId);
        if (ACTIVE_STATES.contains(trip.getStatus())) {
            close(trip);
        }
        return trip;
    }

    @Transactional
    public SesiuneDeplasare cancel(Utilizator user, Long tripId) {
        SesiuneDeplasare trip = findOwned(user, tripId);
        if (ACTIVE_STATES.contains(trip.getStatus())) {
            trip.setStatus(StatusSesiune.ANULAT);
            trip.setOraRealaSosire(LocalDateTime.now());
            events.notifyObservers(TripEvent.cancelled(trip));
        }
        return trip;
    }

    /** Ends a trip left open long after its ETA, so its tracking link stops working. */
    @Transactional
    public void expire(SesiuneDeplasare trip) {
        trip.setStatus(StatusSesiune.ANULAT);
        trip.setOraRealaSosire(LocalDateTime.now());
        sesiuni.save(trip);
        events.notifyObservers(TripEvent.cancelled(trip));
    }

    /**
     * Safe arrival: marks the trip finished; the link expires and observers send the trip summary.
     */
    private void close(SesiuneDeplasare trip) {
        trip.setStatus(StatusSesiune.FINALIZAT);
        trip.setOraRealaSosire(LocalDateTime.now());
        events.notifyObservers(TripEvent.arrived(trip));
    }

    // ------------------------------------------------------------------ alerts and SOS

    /**
     * Raises an alert for a trip. Used by the trip monitor and by the SOS button.
     */
    @Transactional
    public AlertaSos raiseAlert(SesiuneDeplasare trip, TipDeclansare trigger, Double lat, Double lng) {
        return raiseAlert(trip, trigger, lat, lng, null);
    }

    /**
     * Raises an alert for a trip, with an optional detail written by the pedestrian.
     */
    @Transactional
    public AlertaSos raiseAlert(SesiuneDeplasare trip, TipDeclansare trigger, Double lat, Double lng, String note) {
        AlertaSos alert = new AlertaSos();
        alert.setSesiune(trip);
        alert.setUtilizator(trip.getUtilizator());
        alert.setLatitudine(lat);
        alert.setLongitudine(lng);
        alert.setTipDeclansare(trigger);
        alert.setMesaj(note);
        alert.setRezolvata(false);
        alerte.save(alert);

        trip.setStatus(StatusSesiune.ALERTA_EMISA);
        sesiuni.save(trip);

        String message = alertMessage(alert, trip.getUtilizator().getUsername());
        events.notifyObservers(TripEvent.alertRaised(trip.getUtilizator(), trip, trackingLink(trip),
                message, trigger, lat, lng));
        return alert;
    }

    /**
     * "I feel unsafe": the pedestrian warns the companion and the emergency contacts
     * without triggering the siren. Only possible during an active trip.
     */
    @Transactional
    public AlertaSos reportDanger(Utilizator user, Long tripId, PericolRequest request) {
        SesiuneDeplasare trip = findOwned(user, tripId);
        if (!ACTIVE_STATES.contains(trip.getStatus())) {
            throw new ResponseStatusException(BAD_REQUEST, "Deplasarea nu mai este activă.");
        }

        Validation.optionalPosition(request.lat(), request.lng());
        Double lat = request.lat();
        Double lng = request.lng();
        if (lat == null || lng == null) {
            Optional<PunctGps> last = puncte.findFirstBySesiuneIdOrderByMarcajTimpDesc(trip.getId());
            lat = last.map(PunctGps::getLatitudine).orElse(trip.getLatPlecare());
            lng = last.map(PunctGps::getLongitudine).orElse(trip.getLongPlecare());
        }

        String note = Validation.optionalText(request.mesaj(), MAX_NOTE_LENGTH, "mesaj");
        return raiseAlert(trip, TipDeclansare.PERICOL_RAPORTAT, lat, lng, note);
    }

    /**
     * The pedestrian confirms being safe: open alerts are resolved and the companion is told right away.
     */
    @Transactional
    public SesiuneDeplasare markSafe(Utilizator user, Long tripId) {
        SesiuneDeplasare trip = findOwned(user, tripId);
        List<AlertaSos> open = alerte.findBySesiuneId(trip.getId()).stream()
                .filter(AlertaSos::isActiva)
                .toList();
        if (open.isEmpty()) {
            return trip;
        }

        open.forEach(alert -> alert.setRezolvata(true));
        alerte.saveAll(open);
        if (trip.getStatus() == StatusSesiune.ALERTA_EMISA) {
            trip.setStatus(StatusSesiune.IN_DESFASURARE);
        }

        String message = user.getUsername() + " a confirmat că este bine.";
        events.notifyObservers(TripEvent.markedSafe(trip, trackingLink(trip), message));
        return trip;
    }

    /**
     * SOS button: stores the alert and notifies the emergency contacts, with or without an active trip.
     */
    @Transactional
    public AlertaSos sos(Utilizator user, Double lat, Double lng) {
        Optional<SesiuneDeplasare> active = findActive(user);
        if (active.isPresent()) {
            return raiseAlert(active.get(), TipDeclansare.MANUAL_SOS, lat, lng);
        }
        AlertaSos alert = new AlertaSos();
        alert.setUtilizator(user);
        alert.setLatitudine(lat);
        alert.setLongitudine(lng);
        alert.setTipDeclansare(TipDeclansare.MANUAL_SOS);
        alerte.save(alert);
        events.notifyObservers(TripEvent.alertRaised(user, null, null,
                alertMessage(alert, user.getUsername()), TipDeclansare.MANUAL_SOS, lat, lng));
        return alert;
    }

    public static String alertMessage(AlertaSos alert, String username) {
        String text = alertMessage(alert.getTipDeclansare(), username);
        return alert.getMesaj() == null ? text : text + " Mesaj: „" + alert.getMesaj() + "”";
    }

    public static String alertMessage(TipDeclansare trigger, String username) {
        return switch (trigger) {
            case MANUAL_SOS -> username + " a apăsat butonul SOS.";
            case PERICOL_RAPORTAT -> username + " a anunțat că se simte în pericol.";
            case OPRIRE_PRELUNGITA -> username + " stă pe loc de mai mult de 3 minute (sau telefonul nu mai trimite locația).";
            case DEPASIRE_ETA -> username + " nu a ajuns la destinație în timpul estimat.";
        };
    }

    // ------------------------------------------------------------------ companion view

    @Transactional(readOnly = true)
    public UrmarireDto trackingView(String token) {
        SesiuneDeplasare trip = sesiuni.findByTokenLink(token)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Link-ul nu este valid."));

        if (trip.getStatus() == StatusSesiune.FINALIZAT) {
            throw new ResponseStatusException(GONE, trip.getUtilizator().getUsername() + " a ajuns cu bine la "
                    + destinationName(trip) + " (la ora " + trip.getOraRealaSosire().format(TIME) + "). Link-ul a expirat.");
        }
        if (trip.getStatus() == StatusSesiune.ANULAT) {
            throw new ResponseStatusException(GONE, "Deplasarea a fost oprită. Link-ul a expirat.");
        }

        List<Coord> walked = puncte.findBySesiuneIdOrderByMarcajTimpAsc(trip.getId()).stream()
                .map(p -> new Coord(p.getLatitudine(), p.getLongitudine()))
                .toList();

        Utilizator pedestrian = trip.getUtilizator();
        return new UrmarireDto(pedestrian.getUsername(), pedestrian.getTelefon(), trip.getStatus(),
                trip.getTipTraseu(), destinationName(trip), trip.getLatPlecare(), trip.getLongPlecare(),
                trip.getLatDestinatie(), trip.getLongDestinatie(), trip.getOraPlecare(),
                trip.getOraEstimataSosire(), readRoute(trip.getTraseu()), walked, lastAlertMessage(trip));
    }

    // ------------------------------------------------------------------ helpers

    public Optional<SesiuneDeplasare> findActive(Utilizator user) {
        return sesiuni.findFirstByUtilizatorIdAndStatusInOrderByOraPlecareDesc(user.getId(), ACTIVE_STATES);
    }

    public SesiuneDto toDto(SesiuneDeplasare trip) {
        return new SesiuneDto(trip.getId(), trackingLink(trip), trip.getStatus(), trip.getTipTraseu(),
                trip.getNumeDestinatie(), trip.getLatDestinatie(), trip.getLongDestinatie(),
                trip.getOraPlecare(), trip.getOraEstimataSosire(), trip.getOraRealaSosire(),
                readRoute(trip.getTraseu()), lastAlertMessage(trip));
    }

    public String trackingLink(SesiuneDeplasare trip) {
        return baseUrl + "/urmarire.html?t=" + trip.getTokenLink();
    }

    private SesiuneDeplasare findOwned(Utilizator user, Long tripId) {
        SesiuneDeplasare trip = sesiuni.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Deplasarea nu există."));
        if (!trip.getUtilizator().getId().equals(user.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Deplasarea nu îți aparține.");
        }
        return trip;
    }

    private PunctGps addPoint(SesiuneDeplasare trip, double lat, double lng) {
        PunctGps point = new PunctGps();
        point.setSesiune(trip);
        point.setLatitudine(lat);
        point.setLongitudine(lng);
        point.setMarcajTimp(LocalDateTime.now());
        return puncte.save(point);
    }

    private String lastAlertMessage(SesiuneDeplasare trip) {
        if (trip.getId() == null) {
            return null;
        }
        return alerte.findFirstBySesiuneIdOrderByTimestampDeclansareDesc(trip.getId())
                .filter(AlertaSos::isActiva)
                .map(a -> alertMessage(a, trip.getUtilizator().getUsername()))
                .orElse(null);
    }

    private static String destinationName(SesiuneDeplasare trip) {
        String name = trip.getNumeDestinatie();
        return name == null || name.isBlank() ? "destinație" : name;
    }

    /**
     * 256-bit random token, URL-safe; impossible to guess, so the link itself grants access.
     */
    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String writeRoute(List<Coord> route) {
        if (route == null || route.isEmpty()) {
            return null;
        }
        List<Coord> stored = route;
        if (route.size() > MAX_STORED_ROUTE_POINTS) {
            int step = (int) Math.ceil(route.size() / (double) MAX_STORED_ROUTE_POINTS);
            stored = new ArrayList<>();
            for (int i = 0; i < route.size(); i += step) {
                stored.add(route.get(i));
            }
            stored.add(route.get(route.size() - 1));
        }
        try {
            return mapper.writeValueAsString(stored);
        } catch (Exception e) {
            return null;
        }
    }

    private List<Coord> readRoute(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, new TypeReference<List<Coord>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}

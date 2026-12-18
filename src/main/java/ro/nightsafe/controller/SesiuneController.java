package ro.nightsafe.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.GpsRequest;
import ro.nightsafe.dto.GpsResponse;
import ro.nightsafe.dto.MesajDto;
import ro.nightsafe.dto.PericolRequest;
import ro.nightsafe.dto.SesiuneDto;
import ro.nightsafe.dto.StartSesiuneRequest;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.security.RateLimiter;
import ro.nightsafe.service.AuthService;
import ro.nightsafe.service.SesiuneService;

import java.time.Duration;

/**
 * The pedestrian's Walk With Me trips.
 */
@RestController
@RequestMapping("/api/sesiuni")
public class SesiuneController {

    private final SesiuneService sesiuni;
    private final AuthService auth;
    private final RateLimiter rateLimiter;

    public SesiuneController(SesiuneService sesiuni, AuthService auth, RateLimiter rateLimiter) {
        this.sesiuni = sesiuni;
        this.auth = auth;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public SesiuneDto start(@RequestBody StartSesiuneRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        rateLimiter.check("trip|" + user.getId(), 20, Duration.ofHours(1));
        return sesiuni.toDto(sesiuni.start(user, request));
    }

    /**
     * The active trip, e.g. after a page reload; 204 if there is none.
     */
    @GetMapping("/activa")
    public ResponseEntity<SesiuneDto> active(HttpSession session) {
        return sesiuni.findActive(auth.currentUser(session))
                .map(trip -> ResponseEntity.ok(sesiuni.toDto(trip)))
                .orElse(ResponseEntity.noContent().build());
    }

    /**
     * Called by the browser every few seconds while walking.
     */
    @PostMapping("/{id}/gps")
    public GpsResponse position(@PathVariable Long id, @RequestBody GpsRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        rateLimiter.check("gps|" + user.getId(), 120, Duration.ofMinutes(1));
        return sesiuni.updatePosition(user, id, request);
    }

    /**
     * "I feel unsafe": notifies the companion and the emergency contacts.
     */
    @PostMapping("/{id}/pericol")
    public MesajDto reportDanger(@PathVariable Long id, @RequestBody PericolRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        rateLimiter.check("danger|" + user.getId(), 5, Duration.ofMinutes(10));
        sesiuni.reportDanger(user, id, request);
        return new MesajDto("Persoana care te urmărește și contactele tale au fost anunțate.");
    }

    /**
     * Clears the open alerts of the trip once the pedestrian is safe again.
     */
    @PostMapping("/{id}/sunt-bine")
    public SesiuneDto markSafe(@PathVariable Long id, HttpSession session) {
        return sesiuni.toDto(sesiuni.markSafe(auth.currentUser(session), id));
    }

    @PostMapping("/{id}/finalizare")
    public SesiuneDto finish(@PathVariable Long id, HttpSession session) {
        return sesiuni.toDto(sesiuni.finish(auth.currentUser(session), id));
    }

    @PostMapping("/{id}/anulare")
    public SesiuneDto cancel(@PathVariable Long id, HttpSession session) {
        return sesiuni.toDto(sesiuni.cancel(auth.currentUser(session), id));
    }
}

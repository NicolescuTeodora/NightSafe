package ro.nightsafe.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.MesajDto;
import ro.nightsafe.dto.SesizarePublica;
import ro.nightsafe.dto.SesizareRequest;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.security.RateLimiter;
import ro.nightsafe.service.AuthService;
import ro.nightsafe.service.SesizareService;

import java.time.Duration;
import java.util.List;

/**
 * Public hazard map (approved reports only) and new reports.
 */
@RestController
@RequestMapping("/api/sesizari")
public class SesizareController {

    private final SesizareService sesizari;
    private final AuthService auth;
    private final RateLimiter rateLimiter;

    public SesizareController(SesizareService sesizari, AuthService auth, RateLimiter rateLimiter) {
        this.sesizari = sesizari;
        this.auth = auth;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping
    public List<SesizarePublica> approved() {
        return sesizari.approved().stream().map(SesizarePublica::from).toList();
    }

    @PostMapping
    public MesajDto report(@RequestBody SesizareRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        rateLimiter.check("report|" + user.getId(), 10, Duration.ofHours(1));
        sesizari.report(user, request);
        return new MesajDto("Mulțumim! Sesizarea a fost trimisă și apare pe hartă după ce o verifică un administrator.");
    }

    /** Places a new user avoids at night, marked right after sign-up. */
    @PostMapping("/lot")
    public MesajDto reportMany(@RequestBody List<SesizareRequest> requests, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        rateLimiter.check("report-batch|" + user.getId(), 5, Duration.ofHours(1));
        int count = sesizari.reportMany(user, requests);
        return new MesajDto("Mulțumim! Am trimis " + count + (count == 1 ? " loc" : " locuri")
                + " spre verificare. Apar pe hartă după ce le aprobă un administrator.");
    }
}

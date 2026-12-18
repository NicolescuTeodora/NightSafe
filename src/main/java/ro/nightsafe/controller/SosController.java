package ro.nightsafe.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.MesajDto;
import ro.nightsafe.dto.SosRequest;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.security.RateLimiter;
import ro.nightsafe.service.AuthService;
import ro.nightsafe.service.SesiuneService;
import ro.nightsafe.util.Validation;

import java.time.Duration;

@RestController
@RequestMapping("/api/sos")
public class SosController {

    private final SesiuneService sesiuni;
    private final AuthService auth;
    private final RateLimiter rateLimiter;

    public SosController(SesiuneService sesiuni, AuthService auth, RateLimiter rateLimiter) {
        this.sesiuni = sesiuni;
        this.auth = auth;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public MesajDto sos(@RequestBody SosRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        Validation.optionalPosition(request.lat(), request.lng());
        rateLimiter.check("sos|" + user.getId(), 5, Duration.ofMinutes(10));
        sesiuni.sos(user, request.lat(), request.lng());
        return new MesajDto("Alerta a fost trimisă persoanelor de contact.");
    }
}

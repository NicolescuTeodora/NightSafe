package ro.nightsafe.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.Coord;
import ro.nightsafe.dto.EvaluareRequest;
import ro.nightsafe.dto.EvaluareRuta;
import ro.nightsafe.security.ClientAddress;
import ro.nightsafe.security.RateLimiter;
import ro.nightsafe.service.RutareService;
import ro.nightsafe.util.Validation;

import java.time.Duration;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Scores candidate routes received from the browser (SafeRoute).
 */
@RestController
@RequestMapping("/api/rute")
public class RutareController {

    private static final int MAX_ROUTES = 8;
    private static final int MAX_POINTS = 3000;

    private final RutareService rutare;
    private final RateLimiter rateLimiter;

    public RutareController(RutareService rutare, RateLimiter rateLimiter) {
        this.rutare = rutare;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/evaluare")
    public List<EvaluareRuta> score(@RequestBody EvaluareRequest request, HttpServletRequest http) {
        rateLimiter.check("routes|" + ClientAddress.of(http), 60, Duration.ofMinutes(1));
        if (request.rute() == null || request.rute().isEmpty() || request.rute().size() > MAX_ROUTES) {
            throw new ResponseStatusException(BAD_REQUEST, "Trimite între 1 și " + MAX_ROUTES + " trasee.");
        }
        for (List<Coord> route : request.rute()) {
            Validation.route(route, MAX_POINTS);
        }
        return rutare.score(request.rute());
    }
}

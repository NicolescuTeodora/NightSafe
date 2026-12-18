package ro.nightsafe.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.LoginRequest;
import ro.nightsafe.dto.MesajDto;
import ro.nightsafe.dto.RegisterRequest;
import ro.nightsafe.dto.UtilizatorDto;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.security.ClientAddress;
import ro.nightsafe.security.RateLimiter;
import ro.nightsafe.service.AuthService;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final RateLimiter rateLimiter;

    public AuthController(AuthService auth, RateLimiter rateLimiter) {
        this.auth = auth;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register")
    public UtilizatorDto register(@RequestBody RegisterRequest request, HttpServletRequest http) {
        rateLimiter.check("register|" + ClientAddress.of(http), 5, Duration.ofHours(1));
        Utilizator user = auth.register(request);
        startFreshSession(user, http);
        return UtilizatorDto.from(user);
    }

    @PostMapping("/login")
    public UtilizatorDto login(@RequestBody LoginRequest request, HttpServletRequest http) {
        Utilizator user = auth.authenticate(request, ClientAddress.of(http));
        startFreshSession(user, http);
        return UtilizatorDto.from(user);
    }

    @PostMapping("/logout")
    public MesajDto logout(HttpSession session) {
        auth.logout(session);
        return new MesajDto("Te-ai delogat.");
    }

    @GetMapping("/me")
    public UtilizatorDto me(HttpSession session) {
        return UtilizatorDto.from(auth.currentUser(session));
    }

    /** A new session id after login prevents session fixation. */
    private void startFreshSession(Utilizator user, HttpServletRequest http) {
        HttpSession old = http.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        auth.startSession(user, http.getSession(true));
    }
}

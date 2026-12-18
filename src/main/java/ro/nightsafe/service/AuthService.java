package ro.nightsafe.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.LoginRequest;
import ro.nightsafe.dto.RegisterRequest;
import ro.nightsafe.model.Rol;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.UtilizatorRepository;
import ro.nightsafe.security.LoginAttemptService;
import ro.nightsafe.util.Validation;

import java.util.Optional;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

/**
 * Accounts and session-based login. Passwords are stored only as BCrypt hashes.
 */
@Service
public class AuthService {

    private static final String SESSION_USER_ID = "USER_ID";
    private static final int BCRYPT_STRENGTH = 12;
    private static final String WRONG_CREDENTIALS = "Date de autentificare greșite.";

    private final UtilizatorRepository utilizatori;
    private final LoginAttemptService loginAttempts;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    /** Compared against when the account does not exist, so both cases take the same time. */
    private final String dummyHash = encoder.encode("timing-protection");

    public AuthService(UtilizatorRepository utilizatori, LoginAttemptService loginAttempts) {
        this.utilizatori = utilizatori;
        this.loginAttempts = loginAttempts;
    }

    public Utilizator register(RegisterRequest request) {
        String username = Validation.username(request.username());
        String email = Validation.email(request.email());
        String phone = Validation.optionalPhone(request.telefon());
        Validation.password(request.parola());

        if (utilizatori.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(CONFLICT, "Username-ul este deja folosit.");
        }
        if (utilizatori.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(CONFLICT, "Există deja un cont cu acest e-mail.");
        }
        return createUser(username, email, request.parola(), phone, Rol.PIETON);
    }

    public Utilizator createUser(String username, String email, String password, String phone, Rol role) {
        Utilizator user = new Utilizator();
        user.setUsername(username);
        user.setEmail(email);
        user.setHashParola(encoder.encode(password));
        user.setTelefon(phone);
        user.setRol(role);
        return utilizatori.save(user);
    }

    /**
     * Checks the credentials. clientAddress is part of the brute-force key.
     * The caller starts a fresh session afterwards (see {@link #startSession}).
     */
    public Utilizator authenticate(LoginRequest request, String clientAddress) {
        if (request.login() == null || request.login().isBlank() || request.parola() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Completează e-mailul (sau username-ul) și parola.");
        }
        String login = request.login().trim();
        String attemptKey = login.toLowerCase() + "|" + clientAddress;
        loginAttempts.checkNotLocked(attemptKey);

        Optional<Utilizator> account = login.contains("@")
                ? utilizatori.findByEmailIgnoreCase(login)
                : utilizatori.findByUsernameIgnoreCase(login);
        String hash = account.map(Utilizator::getHashParola).orElse(dummyHash);

        if (!encoder.matches(request.parola(), hash) || account.isEmpty()) {
            loginAttempts.recordFailure(attemptKey);
            throw new ResponseStatusException(UNAUTHORIZED, WRONG_CREDENTIALS);
        }
        loginAttempts.recordSuccess(attemptKey);
        return account.get();
    }

    public void startSession(Utilizator user, HttpSession session) {
        session.setAttribute(SESSION_USER_ID, user.getId());
    }

    public void logout(HttpSession session) {
        session.invalidate();
    }

    /** The logged-in user, or 401. */
    public Utilizator currentUser(HttpSession session) {
        Object id = session.getAttribute(SESSION_USER_ID);
        if (id == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "Trebuie să fii autentificat.");
        }
        return utilizatori.findById((Long) id)
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Contul nu mai există."));
    }

    /** The logged-in administrator, or 403. */
    public Utilizator currentAdmin(HttpSession session) {
        Utilizator user = currentUser(session);
        if (user.getRol() != Rol.ADMIN) {
            throw new ResponseStatusException(FORBIDDEN, "Doar administratorul are acces aici.");
        }
        return user;
    }
}

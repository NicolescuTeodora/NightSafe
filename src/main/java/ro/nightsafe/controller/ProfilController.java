package ro.nightsafe.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.ContactRequest;
import ro.nightsafe.dto.FavoritRequest;
import ro.nightsafe.dto.UtilizatorDto;
import ro.nightsafe.model.ContactUrgenta;
import ro.nightsafe.model.LocatieFavorita;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.ContactUrgentaRepository;
import ro.nightsafe.repository.LocatieFavoritaRepository;
import ro.nightsafe.repository.UtilizatorRepository;
import ro.nightsafe.service.AuthService;
import ro.nightsafe.util.Validation;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Pedestrian profile: phone number, emergency contacts and favourite places.
 */
@RestController
@RequestMapping("/api/profil")
public class ProfilController {

    private static final int MAX_CONTACTS = 10;
    private static final int MAX_FAVOURITES = 20;

    private final AuthService auth;
    private final UtilizatorRepository utilizatori;
    private final ContactUrgentaRepository contacte;
    private final LocatieFavoritaRepository favorite;

    public ProfilController(AuthService auth, UtilizatorRepository utilizatori,
                            ContactUrgentaRepository contacte, LocatieFavoritaRepository favorite) {
        this.auth = auth;
        this.utilizatori = utilizatori;
        this.contacte = contacte;
        this.favorite = favorite;
    }

    @PutMapping("/telefon")
    public UtilizatorDto updatePhone(@RequestBody Map<String, String> body, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        user.setTelefon(Validation.optionalPhone(body.get("telefon")));
        return UtilizatorDto.from(utilizatori.save(user));
    }

    // ------------------------------------------------------------------ emergency contacts

    @GetMapping("/contacte")
    public List<ContactUrgenta> contacts(HttpSession session) {
        return contacte.findByUtilizatorIdOrderByIdAsc(auth.currentUser(session).getId());
    }

    @PostMapping("/contacte")
    public ContactUrgenta addContact(@RequestBody ContactRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        String name = Validation.text(request.numeContact(), 100, "numele contactului");
        String phone = Validation.optionalPhone(request.telefonContact());
        String email = Validation.optionalEmail(request.emailContact());
        if (phone == null && email == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Completează telefonul sau e-mailul contactului.");
        }
        if (contacte.findByUtilizatorIdOrderByIdAsc(user.getId()).size() >= MAX_CONTACTS) {
            throw new ResponseStatusException(BAD_REQUEST, "Poți avea cel mult " + MAX_CONTACTS + " persoane de contact.");
        }
        ContactUrgenta contact = new ContactUrgenta();
        contact.setUtilizator(user);
        contact.setNumeContact(name);
        contact.setTelefonContact(phone);
        contact.setEmailContact(email);
        return contacte.save(contact);
    }

    @DeleteMapping("/contacte/{id}")
    public void deleteContact(@PathVariable Long id, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        ContactUrgenta contact = contacte.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Contactul nu există."));
        if (!contact.getUtilizator().getId().equals(user.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Contactul nu îți aparține.");
        }
        contacte.delete(contact);
    }

    // ------------------------------------------------------------------ favourite places

    @GetMapping("/favorite")
    public List<LocatieFavorita> favourites(HttpSession session) {
        return favorite.findByUtilizatorIdOrderByIdAsc(auth.currentUser(session).getId());
    }

    @PostMapping("/favorite")
    public LocatieFavorita addFavourite(@RequestBody FavoritRequest request, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        String label = Validation.text(request.eticheta(), 50, "eticheta");
        String address = Validation.optionalText(request.adresa(), 255, "adresă");
        if (request.latitudine() == null || request.longitudine() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Alege locul pe hartă sau caută adresa.");
        }
        Validation.position(request.latitudine(), request.longitudine());
        if (favorite.findByUtilizatorIdOrderByIdAsc(user.getId()).size() >= MAX_FAVOURITES) {
            throw new ResponseStatusException(BAD_REQUEST, "Poți avea cel mult " + MAX_FAVOURITES + " locuri favorite.");
        }
        LocatieFavorita place = new LocatieFavorita();
        place.setUtilizator(user);
        place.setEticheta(label);
        place.setAdresa(address);
        place.setLatitudine(request.latitudine());
        place.setLongitudine(request.longitudine());
        return favorite.save(place);
    }

    @DeleteMapping("/favorite/{id}")
    public void deleteFavourite(@PathVariable Long id, HttpSession session) {
        Utilizator user = auth.currentUser(session);
        LocatieFavorita place = favorite.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Locul nu există."));
        if (!place.getUtilizator().getId().equals(user.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Locul nu îți aparține.");
        }
        favorite.delete(place);
    }

}

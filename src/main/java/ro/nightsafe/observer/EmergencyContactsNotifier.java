package ro.nightsafe.observer;

import org.springframework.stereotype.Component;
import ro.nightsafe.model.ContactUrgenta;
import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.TipTraseu;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.ContactUrgentaRepository;
import ro.nightsafe.service.EmailService;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Concrete observer: e-mails the pedestrian's emergency contacts (and the pedestrian)
 * when a trip starts, when an alert is raised, when the pedestrian is safe again and on arrival.
 */
@Component
public class EmergencyContactsNotifier implements TripObserver {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final EmailService email;
    private final ContactUrgentaRepository contacte;

    public EmergencyContactsNotifier(TripEventSubject subject, EmailService email, ContactUrgentaRepository contacte) {
        this.email = email;
        this.contacte = contacte;
        subject.attach(this);
    }

    @Override
    public void update(TripEvent event) {
        switch (event.type()) {
            case STARTED -> {
                if (event.notifyContacts()) {
                    sendTripStarted(event);
                }
            }
            case ALERT_RAISED -> sendAlert(event);
            case MARKED_SAFE -> sendSafe(event);
            case ARRIVED -> sendArrival(event);
            case POSITION_UPDATED, CANCELLED -> {
                // Too frequent or not worth an e-mail.
            }
        }
    }

    private void sendTripStarted(TripEvent event) {
        Utilizator user = event.user();
        SesiuneDeplasare trip = event.trip();
        email.send(contactEmails(user),
                "NightSafe: " + user.getUsername() + " a pornit spre casă",
                "Bună,\n\n" + user.getUsername() + " a pornit spre " + destinationName(trip)
                        + " și vrea să-l/s-o însoțești virtual.\n\n"
                        + "Poți vedea pe hartă unde este:\n" + event.trackingLink() + "\n\n"
                        + "Ora estimată de sosire: " + trip.getOraEstimataSosire().format(TIME) + "\n"
                        + "Link-ul nu mai funcționează după ce ajunge.\n\nNightSafe");
    }

    private void sendAlert(TripEvent event) {
        Utilizator user = event.user();
        StringBuilder text = new StringBuilder("ATENȚIE!\n\n").append(event.message()).append("\n\n")
                .append("Ora: ").append(event.time().format(DATE_TIME)).append("\n");
        if (event.lat() != null && event.lng() != null) {
            text.append("Ultima poziție: https://www.google.com/maps?q=")
                    .append(event.lat()).append(',').append(event.lng()).append("\n");
        }
        if (user.getTelefon() != null && !user.getTelefon().isBlank()) {
            text.append("Telefon: ").append(user.getTelefon()).append("\n");
        }
        if (event.trackingLink() != null) {
            text.append("Urmărește în direct: ").append(event.trackingLink()).append("\n");
        }
        text.append("\nDacă nu răspunde la telefon, sună la 112.\n\nNightSafe");
        email.send(withUser(user), "NightSafe ALERTĂ: " + user.getUsername(), text.toString());
    }

    private void sendSafe(TripEvent event) {
        Utilizator user = event.user();
        email.send(withUser(user),
                "NightSafe: " + user.getUsername() + " este bine",
                "Bună,\n\n" + event.message() + "\nOra: " + event.time().format(DATE_TIME) + "\n\n"
                        + "Deplasarea continuă; poți urmări în continuare drumul aici:\n" + event.trackingLink()
                        + "\n\nNightSafe");
    }

    private void sendArrival(TripEvent event) {
        Utilizator user = event.user();
        SesiuneDeplasare trip = event.trip();
        long minutes = Math.max(1, Duration.between(trip.getOraPlecare(), event.time()).toMinutes());
        String routeName = trip.getTipTraseu() == TipTraseu.SAFEROUTE ? "SafeRoute" : "cel mai scurt";

        email.send(withUser(user),
                "NightSafe: " + user.getUsername() + " a ajuns cu bine",
                "Bună,\n\n" + user.getUsername() + " a ajuns cu bine la " + destinationName(trip) + ".\n\n"
                        + "Sinteza drumului:\n"
                        + "  Ora plecării:  " + trip.getOraPlecare().format(DATE_TIME) + "\n"
                        + "  Ora sosirii:   " + event.time().format(DATE_TIME) + "\n"
                        + "  Durata:        " + minutes + " min\n"
                        + "  Traseu:        " + routeName + "\n"
                        + "  Status:        încheiat cu bine\n\nNightSafe");
    }

    private List<String> contactEmails(Utilizator user) {
        return contacte.findByUtilizatorIdOrderByIdAsc(user.getId()).stream()
                .map(ContactUrgenta::getEmailContact)
                .filter(Objects::nonNull)
                .toList();
    }

    private List<String> withUser(Utilizator user) {
        List<String> recipients = new ArrayList<>(contactEmails(user));
        recipients.add(user.getEmail());
        return recipients;
    }

    private static String destinationName(SesiuneDeplasare trip) {
        String name = trip.getNumeDestinatie();
        return name == null || name.isBlank() ? "destinație" : name;
    }
}

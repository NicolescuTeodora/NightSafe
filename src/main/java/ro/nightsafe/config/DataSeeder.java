package ro.nightsafe.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ro.nightsafe.model.ContactUrgenta;
import ro.nightsafe.model.LocatieFavorita;
import ro.nightsafe.model.Rol;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.model.TipPericol;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.ContactUrgentaRepository;
import ro.nightsafe.repository.LocatieFavoritaRepository;
import ro.nightsafe.repository.SesizarePericolRepository;
import ro.nightsafe.repository.UtilizatorRepository;
import ro.nightsafe.service.AuthService;

import java.time.LocalDateTime;
import java.util.List;

import static ro.nightsafe.model.StatusModerare.APROBAT;
import static ro.nightsafe.model.StatusModerare.IN_ASTEPTARE;
import static ro.nightsafe.model.StatusModerare.RESPINS;
import static ro.nightsafe.model.TipPericol.ALEE_BLOCATA;
import static ro.nightsafe.model.TipPericol.CAINI;
import static ro.nightsafe.model.TipPericol.SANTIER;
import static ro.nightsafe.model.TipPericol.STALP_ARS;

/**
 * Fills an empty database with demo accounts and fictional hazard reports in Cluj-Napoca.
 * Runs only when nightsafe.demo-data.enabled=true; turn it off for real use.
 * Safe havens are not seeded: they are real places imported from Google Places.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String ANA_PASSWORD = "Ana2026!";
    private static final String DEMO_PASSWORD = "Demo2026!";

    private final UtilizatorRepository utilizatori;
    private final ContactUrgentaRepository contacte;
    private final LocatieFavoritaRepository favorite;
    private final SesizarePericolRepository sesizari;
    private final AuthService auth;

    @Value("${nightsafe.demo-data.enabled:false}")
    private boolean enabled;

    /** On a public server set ADMIN_PASSWORD, so the admin account does not use the documented password. */
    @Value("${nightsafe.demo-data.admin-password:Admin2026!}")
    private String adminPassword;

    public DataSeeder(UtilizatorRepository utilizatori, ContactUrgentaRepository contacte,
                      LocatieFavoritaRepository favorite, SesizarePericolRepository sesizari, AuthService auth) {
        this.utilizatori = utilizatori;
        this.contacte = contacte;
        this.favorite = favorite;
        this.sesizari = sesizari;
        this.auth = auth;
    }

    private record SampleHazard(double lat, double lng, TipPericol type, String description, StatusModerare status) {
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled || utilizatori.count() > 0) {
            return;
        }
        log.info("Empty database: adding demo accounts and sample hazard reports.");

        auth.createUser("admin", "admin@nightsafe.ro", adminPassword, "0700000000", Rol.ADMIN);
        Utilizator ana = auth.createUser("ana", "ana@exemplu.ro", ANA_PASSWORD, "0711111111", Rol.PIETON);
        List<Utilizator> reporters = List.of(
                ana,
                auth.createUser("mihai", "mihai@exemplu.ro", DEMO_PASSWORD, "0733333333", Rol.PIETON),
                auth.createUser("ioana", "ioana@exemplu.ro", DEMO_PASSWORD, "0744444444", Rol.PIETON),
                auth.createUser("andrei", "andrei@exemplu.ro", DEMO_PASSWORD, "0755555555", Rol.PIETON));

        addContact(ana, "Mama", "0722222222", "mama@exemplu.ro");
        addFavourite(ana, "Cămin", "Strada Observatorului 34, Cluj-Napoca", 46.7570, 23.5946);
        addFavourite(ana, "Facultate", "Strada George Barițiu 26-28, Cluj-Napoca", 46.7726, 23.5851);
        addFavourite(ana, "Centru", "Piața Unirii, Cluj-Napoca", 46.7697, 23.5897);

        List<SampleHazard> hazards = sampleHazards();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < hazards.size(); i++) {
            SampleHazard h = hazards.get(i);
            SesizarePericol report = new SesizarePericol();
            report.setUtilizator(reporters.get(i % reporters.size()));
            report.setTipPericol(h.type());
            report.setDescriere(h.description());
            report.setLatitudine(h.lat());
            report.setLongitudine(h.lng());
            report.setStatusModerare(h.status());
            report.setDataRaportarii(now.minusHours(3L + i * 7L));
            sesizari.save(report);
        }
        log.info("Demo data added: {} users, {} hazard reports.", utilizatori.count(), hazards.size());
    }

    private void addContact(Utilizator user, String name, String phone, String email) {
        ContactUrgenta contact = new ContactUrgenta();
        contact.setUtilizator(user);
        contact.setNumeContact(name);
        contact.setTelefonContact(phone);
        contact.setEmailContact(email);
        contacte.save(contact);
    }

    private void addFavourite(Utilizator user, String label, String address, double lat, double lng) {
        LocatieFavorita place = new LocatieFavorita();
        place.setUtilizator(user);
        place.setEticheta(label);
        place.setAdresa(address);
        place.setLatitudine(lat);
        place.setLongitudine(lng);
        favorite.save(place);
    }

    private static List<SampleHazard> sampleHazards() {
        return List.of(
                // Approved: visible on the map and used by SafeRoute.
                new SampleHazard(46.7612, 23.5928, STALP_ARS, "Str. Observatorului: 3 stâlpi stinși în dreptul parcului", APROBAT),
                new SampleHazard(46.7638, 23.5915, STALP_ARS, "Str. Republicii, la Grădina Botanică: întuneric după ora 22", APROBAT),
                new SampleHazard(46.7605, 23.5885, CAINI, "Haită de câini lângă gardul Grădinii Botanice, seara", APROBAT),
                new SampleHazard(46.7652, 23.5872, ALEE_BLOCATA, "Str. Clinicilor: trotuar închis din cauza schelelor", APROBAT),
                new SampleHazard(46.7668, 23.5898, SANTIER, "Șantier nesemnalizat pe Str. Universității", APROBAT),
                new SampleHazard(46.7690, 23.5795, STALP_ARS, "Aleea din Parcul Central spre Casino nu e luminată", APROBAT),
                new SampleHazard(46.7678, 23.5770, CAINI, "Câini fără stăpân lângă lacul din Parcul Central", APROBAT),
                new SampleHazard(46.7708, 23.5812, STALP_ARS, "Str. Moților: iluminat defect pe aproape 100 m", APROBAT),
                new SampleHazard(46.7722, 23.5862, SANTIER, "Groapă neacoperită pe Str. Barițiu, lângă facultate", APROBAT),
                new SampleHazard(46.7745, 23.5905, ALEE_BLOCATA, "Pasaj pietonal închis lângă Piața Mihai Viteazu", APROBAT),
                new SampleHazard(46.7760, 23.5870, STALP_ARS, "Str. Horea: stâlpi arși pe drumul spre gară", APROBAT),
                new SampleHazard(46.7820, 23.5860, CAINI, "Câini agresivi în zona gării, noaptea", APROBAT),
                new SampleHazard(46.7575, 23.5965, STALP_ARS, "Calea Turzii, după benzinărie: zonă foarte întunecată", APROBAT),
                new SampleHazard(46.7590, 23.5950, SANTIER, "Lucrări la canalizare, colț Observatorului cu Calea Turzii", APROBAT),
                new SampleHazard(46.7632, 23.5808, STALP_ARS, "Campus Hașdeu: aleea dintre cămine neluminată", APROBAT),
                new SampleHazard(46.7645, 23.5835, ALEE_BLOCATA, "Scările spre Str. Pasteur blocate cu materiale", APROBAT),
                new SampleHazard(46.7555, 23.5810, CAINI, "Câini în zona spitalelor din Zorilor", APROBAT),
                new SampleHazard(46.7548, 23.5880, STALP_ARS, "Zorilor, Str. Gheorghe Marinescu: lumină foarte slabă", APROBAT),
                new SampleHazard(46.7700, 23.5960, SANTIER, "Trotuar spart și bandă de protecție pe Bd. Eroilor", APROBAT),
                new SampleHazard(46.7728, 23.6005, STALP_ARS, "Bd. 21 Decembrie 1989: mai mulți stâlpi stinși", APROBAT),
                new SampleHazard(46.7765, 23.6045, ALEE_BLOCATA, "Str. Dorobanților: trecere închisă de un șantier", APROBAT),
                new SampleHazard(46.7790, 23.6140, CAINI, "Câini în parcarea din Mărăști, după ora 23", APROBAT),
                new SampleHazard(46.7675, 23.6280, STALP_ARS, "Aleea din jurul Lacului Gheorgheni neluminată", APROBAT),
                new SampleHazard(46.7720, 23.6230, SANTIER, "Șantier lângă Iulius Mall: pietonii merg pe carosabil", APROBAT),
                new SampleHazard(46.7735, 23.5755, STALP_ARS, "Urcarea spre Cetățuia: fără niciun iluminat", APROBAT),
                new SampleHazard(46.7742, 23.5780, CAINI, "Câini pe dealul Cetățuia, seara", APROBAT),
                new SampleHazard(46.7675, 23.5720, ALEE_BLOCATA, "Pasarela de lângă Sala Polivalentă închisă", APROBAT),
                new SampleHazard(46.7585, 23.5580, STALP_ARS, "Mănăștur, Str. Primăverii: stâlpi arși", APROBAT),
                new SampleHazard(46.7600, 23.5650, SANTIER, "Calea Mănăștur: lucrări, trotuar foarte îngust", APROBAT),
                new SampleHazard(46.7695, 23.5870, STALP_ARS, "Pasajul spre Piața Muzeului: întuneric", APROBAT),
                new SampleHazard(46.7718, 23.5895, CAINI, "Piața Muzeului: grup de câini noaptea", APROBAT),
                new SampleHazard(46.7655, 23.5945, STALP_ARS, "Str. Avram Iancu: iluminat care se aprinde și se stinge", APROBAT),
                new SampleHazard(46.7622, 23.5948, SANTIER, "Groapă în trotuar, zona Piața Cipariu", APROBAT),
                new SampleHazard(46.7582, 23.5905, STALP_ARS, "Aleea dintre căminele din Observator neluminată", APROBAT),

                // Pending: waiting for the administrator.
                new SampleHazard(46.7620, 23.5900, STALP_ARS, "Cred că a ars un stâlp pe Republicii, lângă stația de autobuz", IN_ASTEPTARE),
                new SampleHazard(46.7600, 23.5915, CAINI, "Câine mare nelegat lângă cămin", IN_ASTEPTARE),
                new SampleHazard(46.7710, 23.5835, SANTIER, "Șantier pe Moților, se merge printre mașini", IN_ASTEPTARE),
                new SampleHazard(46.7750, 23.5850, ALEE_BLOCATA, "Gard pus peste alee, nu se mai poate trece", IN_ASTEPTARE),
                new SampleHazard(46.7570, 23.5920, STALP_ARS, "Observatorului 34: nu merge lumina la intrarea în curte", IN_ASTEPTARE),
                new SampleHazard(46.7628, 23.5725, CAINI, "Câini în Parcul Iuliu Hațieganu, seara târziu", IN_ASTEPTARE),
                new SampleHazard(46.7795, 23.5990, SANTIER, "Groapă pe trotuar lângă Piața Mărăști", IN_ASTEPTARE),
                new SampleHazard(46.7660, 23.5815, ALEE_BLOCATA, "Pasajul din Hașdeu e închis noaptea", IN_ASTEPTARE),

                // Rejected: spam and duplicates.
                new SampleHazard(46.7700, 23.5890, STALP_ARS, "test test", RESPINS),
                new SampleHazard(46.7690, 23.5905, CAINI, "vecinul meu e enervant", RESPINS),
                new SampleHazard(46.7712, 23.5925, SANTIER, "aaaaaaa", RESPINS),
                new SampleHazard(46.7680, 23.5880, ALEE_BLOCATA, "Duplicat: deja raportat ieri", RESPINS));
    }
}

package ro.nightsafe.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.ImportRezultat;
import ro.nightsafe.dto.RefugiuDto;
import ro.nightsafe.dto.RefugiuImportRequest;
import ro.nightsafe.dto.RefugiuRequest;
import ro.nightsafe.model.AlertaSos;
import ro.nightsafe.model.PunctRefugiu;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.repository.AlertaSosRepository;
import ro.nightsafe.service.AuthService;
import ro.nightsafe.service.OsmImportService;
import ro.nightsafe.service.RefugiuService;
import ro.nightsafe.service.SesizareService;

import java.util.List;
import java.util.Map;

/**
 * Administrator / dispatcher panel. Every endpoint requires the ADMIN role.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthService auth;
    private final SesizareService sesizari;
    private final RefugiuService refugii;
    private final AlertaSosRepository alerte;
    private final OsmImportService osm;

    public AdminController(AuthService auth, SesizareService sesizari, RefugiuService refugii,
                           AlertaSosRepository alerte, OsmImportService osm) {
        this.auth = auth;
        this.sesizari = sesizari;
        this.refugii = refugii;
        this.alerte = alerte;
        this.osm = osm;
    }

    // ------------------------------------------------------------------ hazard moderation

    @GetMapping("/sesizari")
    public List<SesizarePericol> reports(@RequestParam(required = false) StatusModerare status, HttpSession session) {
        auth.currentAdmin(session);
        return sesizari.findAll(status);
    }

    /**
     * Imports the unlit streets of Cluj-Napoca from OpenStreetMap, so the map has data from day one.
     */
    @PostMapping("/sesizari/import-osm")
    public ImportRezultat importUnlitStreets(HttpSession session) {
        return osm.importUnlitStreets(auth.currentAdmin(session));
    }

    @PutMapping("/sesizari/{id}/aproba")
    public SesizarePericol approve(@PathVariable Long id, HttpSession session) {
        auth.currentAdmin(session);
        return sesizari.changeStatus(id, StatusModerare.APROBAT);
    }

    @PutMapping("/sesizari/{id}/respinge")
    public SesizarePericol reject(@PathVariable Long id, HttpSession session) {
        auth.currentAdmin(session);
        return sesizari.changeStatus(id, StatusModerare.RESPINS);
    }

    /**
     * Removes abusive or spam reports.
     */
    @DeleteMapping("/sesizari/{id}")
    public void deleteReport(@PathVariable Long id, HttpSession session) {
        auth.currentAdmin(session);
        sesizari.delete(id);
    }

    // ------------------------------------------------------------------ safe havens

    @GetMapping("/refugii")
    public List<RefugiuDto> havens(HttpSession session) {
        auth.currentAdmin(session);
        return refugii.list(false, null, null);
    }

    @GetMapping("/refugii/statistici")
    public Map<String, Long> havenStats(HttpSession session) {
        auth.currentAdmin(session);
        return Map.of("importateDinGoogle", refugii.importedCount());
    }

    @PostMapping("/refugii")
    public PunctRefugiu createHaven(@RequestBody RefugiuRequest request, HttpSession session) {
        auth.currentAdmin(session);
        return refugii.create(request);
    }

    @PutMapping("/refugii/{id}")
    public PunctRefugiu updateHaven(@PathVariable Long id, @RequestBody RefugiuRequest request, HttpSession session) {
        auth.currentAdmin(session);
        return refugii.update(id, request);
    }

    @DeleteMapping("/refugii/{id}")
    public void deleteHaven(@PathVariable Long id, HttpSession session) {
        auth.currentAdmin(session);
        refugii.delete(id);
    }

    /**
     * Receives real places found with Google Places in the admin page and stores them.
     */
    @PostMapping("/refugii/import")
    public ImportRezultat importHavens(@RequestBody List<RefugiuImportRequest> places, HttpSession session) {
        auth.currentAdmin(session);
        return refugii.importFromGoogle(places);
    }

    // ------------------------------------------------------------------ alerts

    @GetMapping("/alerte")
    public List<AlertaSos> alerts(HttpSession session) {
        auth.currentAdmin(session);
        return alerte.findTop50ByOrderByTimestampDeclansareDesc();
    }
}

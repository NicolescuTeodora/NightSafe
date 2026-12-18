package ro.nightsafe.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ro.nightsafe.dto.ImportRezultat;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;
import ro.nightsafe.model.SursaSesizare;
import ro.nightsafe.model.TipPericol;
import ro.nightsafe.model.Utilizator;
import ro.nightsafe.repository.SesizarePericolRepository;
import ro.nightsafe.util.GeoUtil;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;

/**
 * Fills the map before the app has users: imports the streets and paths of Cluj-Napoca that
 * OpenStreetMap marks as unlit (lit=no). They are added as approved unlit zones; the
 * administrator can reject or delete any of them later.
 */
@Service
public class OsmImportService {

    private static final String OVERPASS_URL = "https://overpass-api.de/api/interpreter";

    /** Cluj-Napoca: south, west, north, east. */
    private static final String CLUJ_BOUNDS = "46.735,23.530,46.800,23.665";

    private static final String QUERY = """
            [out:json][timeout:60];
            way["highway"~"^(footway|path|pedestrian|steps|living_street|residential|service|unclassified|tertiary|secondary|primary)$"]["lit"="no"](%s);
            out tags geom;
            """.formatted(CLUJ_BOUNDS);

    /** One point is stored every 200 m of an unlit way, so long streets are covered too. */
    private static final double POINT_SPACING_METERS = 200;

    private static final Map<String, String> WAY_NAMES = Map.of(
            "footway", "alee pietonală",
            "path", "potecă",
            "pedestrian", "zonă pietonală",
            "steps", "scări",
            "service", "drum de acces",
            "living_street", "stradă rezidențială");

    private final SesizarePericolRepository sesizari;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    public OsmImportService(SesizarePericolRepository sesizari, ObjectMapper json) {
        this.sesizari = sesizari;
        this.json = json;
    }

    @Transactional
    public ImportRezultat importUnlitStreets(Utilizator admin) {
        Set<String> knownKeys = sesizari.findAllExternalKeys();
        List<SesizarePericol> added = new ArrayList<>();

        for (JsonNode way : fetchUnlitWays()) {
            List<double[]> geometry = geometryOf(way);
            if (geometry.size() < 2) {
                continue;
            }
            String description = describe(way.path("tags"));
            List<double[]> points = samplePoints(geometry);

            for (int i = 0; i < points.size(); i++) {
                String key = "osm:way/" + way.path("id").asLong() + ":" + i;
                if (knownKeys.contains(key)) {
                    continue;
                }
                added.add(newZone(admin, points.get(i), description, key));
            }
        }

        sesizari.saveAll(added);
        return new ImportRezultat(added.size(), 0);
    }

    // ------------------------------------------------------------------ Overpass API

    private JsonNode fetchUnlitWays() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(OVERPASS_URL))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("User-Agent", "NightSafe/1.0 (student project)")
                .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(QUERY, StandardCharsets.UTF_8)))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw unavailable();
            }
            return json.readTree(response.body()).path("elements");
        } catch (IOException e) {
            throw unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(BAD_GATEWAY,
                "OpenStreetMap nu răspunde acum. Încearcă din nou peste câteva minute.");
    }

    // ------------------------------------------------------------------ geometry

    /** Way points as [lat, lng]. */
    private static List<double[]> geometryOf(JsonNode way) {
        List<double[]> points = new ArrayList<>();
        for (JsonNode node : way.path("geometry")) {
            points.add(new double[]{node.path("lat").asDouble(), node.path("lon").asDouble()});
        }
        return points;
    }

    /** Points every POINT_SPACING_METERS along the way (just the middle for a short way). */
    private static List<double[]> samplePoints(List<double[]> geometry) {
        double length = 0;
        for (int i = 1; i < geometry.size(); i++) {
            length += segmentLength(geometry, i);
        }

        List<double[]> points = new ArrayList<>();
        if (length <= POINT_SPACING_METERS) {
            points.add(pointAt(geometry, length / 2));
            return points;
        }
        for (double d = POINT_SPACING_METERS / 2; d < length; d += POINT_SPACING_METERS) {
            points.add(pointAt(geometry, d));
        }
        return points;
    }

    /** Point found by walking the given distance along the way. */
    private static double[] pointAt(List<double[]> geometry, double distance) {
        double walked = 0;
        for (int i = 1; i < geometry.size(); i++) {
            double segment = segmentLength(geometry, i);
            if (walked + segment >= distance && segment > 0) {
                double t = (distance - walked) / segment;
                double[] a = geometry.get(i - 1);
                double[] b = geometry.get(i);
                return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
            }
            walked += segment;
        }
        return geometry.get(geometry.size() - 1);
    }

    private static double segmentLength(List<double[]> geometry, int i) {
        double[] a = geometry.get(i - 1);
        double[] b = geometry.get(i);
        return GeoUtil.distance(a[0], a[1], b[0], b[1]);
    }

    // ------------------------------------------------------------------ reports

    private static String describe(JsonNode tags) {
        String name = tags.path("name").asText("");
        String place = name.isBlank() ? WAY_NAMES.getOrDefault(tags.path("highway").asText(), "stradă") : name;
        String description = "Neluminat noaptea: " + place + " (OpenStreetMap)";
        return description.length() <= 500 ? description : description.substring(0, 500);
    }

    private static SesizarePericol newZone(Utilizator admin, double[] point, String description, String key) {
        SesizarePericol zone = new SesizarePericol();
        zone.setUtilizator(admin);
        zone.setTipPericol(TipPericol.ZONA_NELUMINATA);
        zone.setDescriere(description);
        zone.setLatitudine(point[0]);
        zone.setLongitudine(point[1]);
        zone.setStatusModerare(StatusModerare.APROBAT);
        zone.setSursa(SursaSesizare.OPENSTREETMAP);
        zone.setCheieExterna(key);
        return zone;
    }
}

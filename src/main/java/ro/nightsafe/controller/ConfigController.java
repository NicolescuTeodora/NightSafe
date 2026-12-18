package ro.nightsafe.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Settings the browser needs: the Google Maps key and whether walk simulation is offered.
 */
@RestController
public class ConfigController {

    @Value("${nightsafe.google-maps-key}")
    private String googleMapsKey;

    @Value("${nightsafe.simulation.enabled:false}")
    private boolean simulationEnabled;

    @GetMapping("/api/config")
    public Map<String, Object> config() {
        return Map.of("googleMapsKey", googleMapsKey, "simulare", simulationEnabled);
    }
}

package ro.nightsafe.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.UrmarireDto;
import ro.nightsafe.service.SesiuneService;

/**
 * Companion view: no account needed, access is granted by the token in the link.
 */
@RestController
@RequestMapping("/api/urmarire")
public class UrmarireController {

    private final SesiuneService sesiuni;

    public UrmarireController(SesiuneService sesiuni) {
        this.sesiuni = sesiuni;
    }

    @GetMapping("/{token}")
    public UrmarireDto track(@PathVariable String token) {
        return sesiuni.trackingView(token);
    }
}

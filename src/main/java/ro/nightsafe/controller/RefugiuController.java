package ro.nightsafe.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.nightsafe.dto.RefugiuDto;
import ro.nightsafe.service.RefugiuService;

import java.util.List;

/**
 * Safe havens for the pedestrian map. All places are returned unless openNow=true.
 */
@RestController
@RequestMapping("/api/refugii")
public class RefugiuController {

    private final RefugiuService refugii;

    public RefugiuController(RefugiuService refugii) {
        this.refugii = refugii;
    }

    @GetMapping
    public List<RefugiuDto> list(@RequestParam(defaultValue = "false") boolean deschiseAcum,
                                 @RequestParam(required = false) Double lat,
                                 @RequestParam(required = false) Double lng) {
        return refugii.list(deschiseAcum, lat, lng);
    }
}

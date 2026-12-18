package ro.nightsafe.observer;

import org.springframework.stereotype.Component;
import ro.nightsafe.service.UnsafeZoneService;

/**
 * Concrete observer: when danger alerts repeat in the same area, it suggests that place to the
 * administrator as unsafe. Added without changing the code that raises the alerts.
 */
@Component
public class UnsafeZoneDetector implements TripObserver {

    private final UnsafeZoneService zones;

    public UnsafeZoneDetector(TripEventSubject subject, UnsafeZoneService zones) {
        this.zones = zones;
        subject.attach(this);
    }

    @Override
    public void update(TripEvent event) {
        boolean placeAlert = event.type() == TripEventType.ALERT_RAISED
                && UnsafeZoneService.PLACE_ALERTS.contains(event.trigger());
        if (placeAlert && event.lat() != null && event.lng() != null) {
            zones.registerAlert(event.user(), event.lat(), event.lng());
        }
    }
}

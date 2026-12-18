package ro.nightsafe.model;

/**
 * Where a hazard report comes from.
 */
public enum SursaSesizare {
    /** Reported from the map by a pedestrian. */
    UTILIZATOR,
    /** Marked by a new user right after sign-up ("places I avoid at night"). */
    INREGISTRARE,
    /** Unlit street imported from OpenStreetMap by an administrator. */
    OPENSTREETMAP,
    /** Created automatically where several danger alerts were raised. */
    ALERTE_REPETATE
}

package ro.nightsafe.model;

/**
 * Category of a reported hazard.
 * Users report every place as LOC_NESIGUR with their own description. ZONA_NELUMINATA comes from
 * OpenStreetMap; the remaining values describe the demo data. Unlit places weigh more in SafeRoute.
 */
public enum TipPericol {
    LOC_NESIGUR,
    ZONA_NELUMINATA,
    STALP_ARS,
    ALEE_BLOCATA,
    CAINI,
    SANTIER
}

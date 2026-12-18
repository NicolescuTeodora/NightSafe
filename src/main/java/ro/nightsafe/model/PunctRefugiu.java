package ro.nightsafe.model;

import jakarta.persistence.*;

import java.time.LocalTime;

/**
 * A safe haven: a public place where a pedestrian can find help.
 */
@Entity
@Table(name = "puncte_refugiu")
public class PunctRefugiu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nume_locatie", nullable = false)
    private String numeLocatie;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_locatie", nullable = false, length = 30)
    private TipLocatie tipLocatie;

    @Column(name = "adresa")
    private String adresa;

    @Column(name = "este_non_stop", nullable = false)
    private Boolean esteNonStop = Boolean.TRUE;

    /** Opening hours, used only when the place is not open 24/7. */
    @Column(name = "ora_deschidere")
    private LocalTime oraDeschidere;

    @Column(name = "ora_inchidere")
    private LocalTime oraInchidere;

    @Column(name = "telefon_contact", length = 30)
    private String telefonContact;

    @Column(name = "latitudine", nullable = false)
    private Double latitudine;

    @Column(name = "longitudine", nullable = false)
    private Double longitudine;

    /** Set for places imported from Google Places; null for places added manually. */
    @Column(name = "google_place_id", unique = true)
    private String googlePlaceId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumeLocatie() {
        return numeLocatie;
    }

    public void setNumeLocatie(String numeLocatie) {
        this.numeLocatie = numeLocatie;
    }

    public TipLocatie getTipLocatie() {
        return tipLocatie;
    }

    public void setTipLocatie(TipLocatie tipLocatie) {
        this.tipLocatie = tipLocatie;
    }

    public String getAdresa() {
        return adresa;
    }

    public void setAdresa(String adresa) {
        this.adresa = adresa;
    }

    public Boolean getEsteNonStop() {
        return esteNonStop;
    }

    public void setEsteNonStop(Boolean esteNonStop) {
        this.esteNonStop = esteNonStop;
    }

    public LocalTime getOraDeschidere() {
        return oraDeschidere;
    }

    public void setOraDeschidere(LocalTime oraDeschidere) {
        this.oraDeschidere = oraDeschidere;
    }

    public LocalTime getOraInchidere() {
        return oraInchidere;
    }

    public void setOraInchidere(LocalTime oraInchidere) {
        this.oraInchidere = oraInchidere;
    }

    public String getTelefonContact() {
        return telefonContact;
    }

    public void setTelefonContact(String telefonContact) {
        this.telefonContact = telefonContact;
    }

    public Double getLatitudine() {
        return latitudine;
    }

    public void setLatitudine(Double latitudine) {
        this.latitudine = latitudine;
    }

    public Double getLongitudine() {
        return longitudine;
    }

    public void setLongitudine(Double longitudine) {
        this.longitudine = longitudine;
    }

    public String getGooglePlaceId() {
        return googlePlaceId;
    }

    public void setGooglePlaceId(String googlePlaceId) {
        this.googlePlaceId = googlePlaceId;
    }

    /**
     * Returns true if the place is open at the given time.
     * Handles schedules that pass midnight (for example 20:00 - 06:00).
     */
    public boolean esteDeschisLa(LocalTime ora) {
        if (Boolean.TRUE.equals(esteNonStop)) {
            return true;
        }
        if (oraDeschidere == null || oraInchidere == null) {
            return false;
        }
        if (oraDeschidere.isBefore(oraInchidere)) {
            return !ora.isBefore(oraDeschidere) && ora.isBefore(oraInchidere);
        }
        return !ora.isBefore(oraDeschidere) || ora.isBefore(oraInchidere);
    }
}

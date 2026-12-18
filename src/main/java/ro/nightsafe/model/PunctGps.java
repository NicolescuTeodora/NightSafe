package ro.nightsafe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A position received from the pedestrian during a trip.
 */
@Entity
@Table(name = "puncte_gps_traseu")
public class PunctGps {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_sesiune")
    private SesiuneDeplasare sesiune;

    @Column(name = "latitudine", nullable = false)
    private Double latitudine;

    @Column(name = "longitudine", nullable = false)
    private Double longitudine;

    /** Named marcaj_timp because TIMESTAMP is an SQL keyword. */
    @Column(name = "marcaj_timp", nullable = false)
    private LocalDateTime marcajTimp = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public SesiuneDeplasare getSesiune() {
        return sesiune;
    }

    public void setSesiune(SesiuneDeplasare sesiune) {
        this.sesiune = sesiune;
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

    public LocalDateTime getMarcajTimp() {
        return marcajTimp;
    }

    public void setMarcajTimp(LocalDateTime marcajTimp) {
        this.marcajTimp = marcajTimp;
    }
}

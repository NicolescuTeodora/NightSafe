package ro.nightsafe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * An alert: SOS pressed manually or raised automatically by the server.
 */
@Entity
@Table(name = "alerte_sos")
public class AlertaSos {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sesiune")
    private SesiuneDeplasare sesiune;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_utilizator")
    private Utilizator utilizator;

    @Column(name = "latitudine")
    private Double latitudine;

    @Column(name = "longitudine")
    private Double longitudine;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_declansare", nullable = false, length = 30)
    private TipDeclansare tipDeclansare;

    /** Optional detail written by the pedestrian (for example "someone is following me"). */
    @Column(name = "mesaj", length = 200)
    private String mesaj;

    /** Set to true when the pedestrian confirms being safe again. */
    @Column(name = "rezolvata")
    private Boolean rezolvata;

    @Column(name = "timestamp_declansare", nullable = false)
    private LocalDateTime timestampDeclansare = LocalDateTime.now();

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

    public Utilizator getUtilizator() {
        return utilizator;
    }

    public void setUtilizator(Utilizator utilizator) {
        this.utilizator = utilizator;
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

    public TipDeclansare getTipDeclansare() {
        return tipDeclansare;
    }

    public void setTipDeclansare(TipDeclansare tipDeclansare) {
        this.tipDeclansare = tipDeclansare;
    }

    public String getMesaj() {
        return mesaj;
    }

    public void setMesaj(String mesaj) {
        this.mesaj = mesaj;
    }

    public Boolean getRezolvata() {
        return rezolvata;
    }

    public void setRezolvata(Boolean rezolvata) {
        this.rezolvata = rezolvata;
    }

    public LocalDateTime getTimestampDeclansare() {
        return timestampDeclansare;
    }

    public void setTimestampDeclansare(LocalDateTime timestampDeclansare) {
        this.timestampDeclansare = timestampDeclansare;
    }

    public String getUsername() {
        return utilizator != null ? utilizator.getUsername() : null;
    }

    public Long getIdSesiune() {
        return sesiune != null ? sesiune.getId() : null;
    }

    public boolean isActiva() {
        return !Boolean.TRUE.equals(rezolvata);
    }
}

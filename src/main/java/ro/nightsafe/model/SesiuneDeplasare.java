package ro.nightsafe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A monitored trip (Walk With Me).
 */
@Entity
@Table(name = "sesiuni_deplasare")
public class SesiuneDeplasare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_utilizator")
    private Utilizator utilizator;

    /** Random token used in the companion link. */
    @JsonIgnore
    @Column(name = "token_link", nullable = false, unique = true, length = 64)
    private String tokenLink;

    @Column(name = "lat_plecare", nullable = false)
    private Double latPlecare;

    @Column(name = "long_plecare", nullable = false)
    private Double longPlecare;

    @Column(name = "lat_destinatie", nullable = false)
    private Double latDestinatie;

    @Column(name = "long_destinatie", nullable = false)
    private Double longDestinatie;

    @Column(name = "nume_destinatie")
    private String numeDestinatie;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_traseu", nullable = false, length = 30)
    private TipTraseu tipTraseu;

    /** Chosen route as a JSON array of coordinates. */
    @JsonIgnore
    @Column(name = "traseu", length = 30000)
    private String traseu;

    @Column(name = "ora_plecare", nullable = false)
    private LocalDateTime oraPlecare;

    @Column(name = "ora_estimata_sosire", nullable = false)
    private LocalDateTime oraEstimataSosire;

    @Column(name = "ora_reala_sosire")
    private LocalDateTime oraRealaSosire;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StatusSesiune status = StatusSesiune.IN_DESFASURARE;

    @JsonIgnore
    @OneToMany(mappedBy = "sesiune", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PunctGps> puncte = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }

    public void setUtilizator(Utilizator utilizator) {
        this.utilizator = utilizator;
    }

    public String getTokenLink() {
        return tokenLink;
    }

    public void setTokenLink(String tokenLink) {
        this.tokenLink = tokenLink;
    }

    public Double getLatPlecare() {
        return latPlecare;
    }

    public void setLatPlecare(Double latPlecare) {
        this.latPlecare = latPlecare;
    }

    public Double getLongPlecare() {
        return longPlecare;
    }

    public void setLongPlecare(Double longPlecare) {
        this.longPlecare = longPlecare;
    }

    public Double getLatDestinatie() {
        return latDestinatie;
    }

    public void setLatDestinatie(Double latDestinatie) {
        this.latDestinatie = latDestinatie;
    }

    public Double getLongDestinatie() {
        return longDestinatie;
    }

    public void setLongDestinatie(Double longDestinatie) {
        this.longDestinatie = longDestinatie;
    }

    public String getNumeDestinatie() {
        return numeDestinatie;
    }

    public void setNumeDestinatie(String numeDestinatie) {
        this.numeDestinatie = numeDestinatie;
    }

    public TipTraseu getTipTraseu() {
        return tipTraseu;
    }

    public void setTipTraseu(TipTraseu tipTraseu) {
        this.tipTraseu = tipTraseu;
    }

    public String getTraseu() {
        return traseu;
    }

    public void setTraseu(String traseu) {
        this.traseu = traseu;
    }

    public LocalDateTime getOraPlecare() {
        return oraPlecare;
    }

    public void setOraPlecare(LocalDateTime oraPlecare) {
        this.oraPlecare = oraPlecare;
    }

    public LocalDateTime getOraEstimataSosire() {
        return oraEstimataSosire;
    }

    public void setOraEstimataSosire(LocalDateTime oraEstimataSosire) {
        this.oraEstimataSosire = oraEstimataSosire;
    }

    public LocalDateTime getOraRealaSosire() {
        return oraRealaSosire;
    }

    public void setOraRealaSosire(LocalDateTime oraRealaSosire) {
        this.oraRealaSosire = oraRealaSosire;
    }

    public StatusSesiune getStatus() {
        return status;
    }

    public void setStatus(StatusSesiune status) {
        this.status = status;
    }

    public List<PunctGps> getPuncte() {
        return puncte;
    }

    public void setPuncte(List<PunctGps> puncte) {
        this.puncte = puncte;
    }
}

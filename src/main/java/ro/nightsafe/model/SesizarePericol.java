package ro.nightsafe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A hazard reported by a pedestrian; public only after approval.
 */
@Entity
@Table(name = "sesizari_pericole")
public class SesizarePericol {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_utilizator")
    private Utilizator utilizator;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_pericol", nullable = false, length = 30)
    private TipPericol tipPericol;

    @Column(name = "descriere", length = 500)
    private String descriere;

    @Column(name = "latitudine", nullable = false)
    private Double latitudine;

    @Column(name = "longitudine", nullable = false)
    private Double longitudine;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_moderare", nullable = false, length = 30)
    private StatusModerare statusModerare = StatusModerare.IN_ASTEPTARE;

    @Column(name = "data_raportarii", nullable = false)
    private LocalDateTime dataRaportarii = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "sursa", length = 30)
    private SursaSesizare sursa = SursaSesizare.UTILIZATOR;

    /** Id in the external source (e.g. "osm:way/123:0"), so a re-import adds no duplicates. */
    @JsonIgnore
    @Column(name = "cheie_externa", unique = true, length = 80)
    private String cheieExterna;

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

    public TipPericol getTipPericol() {
        return tipPericol;
    }

    public void setTipPericol(TipPericol tipPericol) {
        this.tipPericol = tipPericol;
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = descriere;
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

    public StatusModerare getStatusModerare() {
        return statusModerare;
    }

    public void setStatusModerare(StatusModerare statusModerare) {
        this.statusModerare = statusModerare;
    }

    public LocalDateTime getDataRaportarii() {
        return dataRaportarii;
    }

    public void setDataRaportarii(LocalDateTime dataRaportarii) {
        this.dataRaportarii = dataRaportarii;
    }

    /** Reports saved before this column existed count as user reports. */
    public SursaSesizare getSursa() {
        return sursa != null ? sursa : SursaSesizare.UTILIZATOR;
    }

    public void setSursa(SursaSesizare sursa) {
        this.sursa = sursa;
    }

    public String getCheieExterna() {
        return cheieExterna;
    }

    public void setCheieExterna(String cheieExterna) {
        this.cheieExterna = cheieExterna;
    }

    /**
     * Username of the reporter, shown only in the admin panel.
     */
    public String getRaportatDe() {
        return utilizator != null ? utilizator.getUsername() : null;
    }
}

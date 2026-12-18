package ro.nightsafe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/**
 * A person notified about alerts and safe arrival.
 */
@Entity
@Table(name = "contacte_urgenta")
public class ContactUrgenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_utilizator")
    private Utilizator utilizator;

    @Column(name = "nume_contact", nullable = false)
    private String numeContact;

    @Column(name = "telefon_contact", length = 30)
    private String telefonContact;

    @Column(name = "email_contact")
    private String emailContact;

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

    public String getNumeContact() {
        return numeContact;
    }

    public void setNumeContact(String numeContact) {
        this.numeContact = numeContact;
    }

    public String getTelefonContact() {
        return telefonContact;
    }

    public void setTelefonContact(String telefonContact) {
        this.telefonContact = telefonContact;
    }

    public String getEmailContact() {
        return emailContact;
    }

    public void setEmailContact(String emailContact) {
        this.emailContact = emailContact;
    }
}

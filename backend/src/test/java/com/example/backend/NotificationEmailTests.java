package com.example.backend;

import com.example.backend.entity.Affectation;
import com.example.backend.entity.Alerte;
import com.example.backend.entity.Culture;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Exploitation;
import com.example.backend.entity.Parcelle;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.entity.Variete;
import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.NiveauAlerte;
import com.example.backend.enums.TypeAlerte;
import com.example.backend.repository.AffectationRepository;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.impl.NotificationEmailServiceImpl;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** E-mails métier : avis de l'agronome et alertes météo critiques. */
class NotificationEmailTests {
    private static final Instant DEMANDE = Instant.parse("2026-12-09T08:30:00Z");

    private JavaMailSender mail;
    private ObjectProvider<JavaMailSender> serveurMail;
    private AffectationRepository affectations;
    private CompteKeycloakService comptes;
    private NotificationEmailServiceImpl service;
    private Utilisateur agriculteur;
    private Utilisateur agronome;
    private Parcelle parcelle;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparer() {
        mail = mock(JavaMailSender.class);
        when(mail.createMimeMessage()).thenAnswer(appel -> new MimeMessage(Session.getInstance(new Properties())));
        serveurMail = mock(ObjectProvider.class);
        when(serveurMail.getIfAvailable()).thenReturn(mail);
        affectations = mock(AffectationRepository.class);
        comptes = mock(CompteKeycloakService.class);
        service = new NotificationEmailServiceImpl(serveurMail, affectations, comptes, Runnable::run,
                "no-reply@smartagri.local", "http://localhost:4200", "Africa/Tunis");

        agriculteur = Utilisateur.builder().id(1L).keycloakId("kc-agri").prenom("Oussema").nom("Gobji")
                .email("oussema@example.test").build();
        agronome = Utilisateur.builder().id(2L).keycloakId("kc-agro").prenom("Ayoub").nom("Saidi")
                .email("ayoub@example.test").build();
        when(comptes.consulter("kc-agri")).thenReturn(compte(true));
        when(comptes.consulter("kc-agro")).thenReturn(compte(true));
        parcelle = Parcelle.builder().id(5L).nom("Parcelle nord")
                .exploitation(Exploitation.builder().id(3L).nom("Ferme de Sousse").build()).build();
    }

    @Test
    void avisDiagnosticEnvoyeALAuteur() throws Exception {
        service.avisDiagnosticDonne(diagnostic("Traiter <vite> & surveiller"));

        MimeMessage message = envoye();
        assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo("oussema@example.test");
        assertThat(message.getSubject()).isEqualTo("SmartAgri : l’agronome a donné son avis sur votre diagnostic");
        String contenu = contenu(message);
        assertThat(contenu).contains("Bonjour Oussema", "Ayoub Saidi a examiné la photo envoyée le 09/12/2026 à 09:30 pour",
                "Tomate Rio Grande", "Parcelle nord", "Résultat corrigé", "Mildiou",
                "http://localhost:4200/diagnostics/12");
        // Le texte saisi par l'agronome est échappé dans la version HTML, et seulement là.
        assertThat(contenu).contains("Traiter &lt;vite&gt; &amp; surveiller");
        assertThat(contenu.split("<vite>", -1)).hasSize(2);
    }

    @Test
    void envoiApresLaValidationDeLaTransaction() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.avisDiagnosticDonne(diagnostic("Commentaire"));
            verify(mail, never()).send(any(MimeMessage.class));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            verify(mail).send(any(MimeMessage.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void lEnvoiPartEnArrierePlanSansRetenirLaRequete() {
        List<Runnable> enAttente = new ArrayList<>();
        service = new NotificationEmailServiceImpl(serveurMail, affectations, comptes, enAttente::add,
                "no-reply@smartagri.local", "http://localhost:4200", "Africa/Tunis");

        service.avisDiagnosticDonne(diagnostic("Commentaire"));

        verify(mail, never()).send(any(MimeMessage.class));
        verify(comptes, never()).consulter(any());
        assertThat(enAttente).hasSize(1);
        enAttente.getFirst().run();
        verify(mail).send(any(MimeMessage.class));
    }

    @Test
    void aucunEnvoiVersUnCompteDesactive() {
        when(comptes.consulter("kc-agri")).thenReturn(compte(false));

        service.avisDiagnosticDonne(diagnostic("Commentaire"));

        verify(mail, never()).send(any(MimeMessage.class));
    }

    @Test
    void unEchecDEnvoiNInterromptPasLActionMetier() {
        doThrow(new MailSendException("SMTP indisponible")).when(mail).send(any(MimeMessage.class));

        assertThatCode(() -> service.avisDiagnosticDonne(diagnostic("Commentaire"))).doesNotThrowAnyException();
    }

    @Test
    void sansServeurDEmailRienNEstEnvoye() {
        when(serveurMail.getIfAvailable()).thenReturn(null);

        assertThatCode(() -> service.avisDiagnosticDonne(diagnostic("Commentaire"))).doesNotThrowAnyException();
        verify(comptes, never()).consulter(any());
    }

    @Test
    void alertesCritiquesRegroupeesDansUnSeulEMailParPersonneAffectee() throws Exception {
        when(affectations.findByParcelle_IdOrderByIdDesc(5L)).thenReturn(List.of(
                Affectation.builder().utilisateur(agriculteur).parcelle(parcelle).build(),
                Affectation.builder().utilisateur(agronome).parcelle(parcelle).build()));
        Alerte tardive = alerte(TypeAlerte.GEL, "2026-12-11T06:00:00Z", -4.2, -3.0, "°C");
        Alerte proche = alerte(TypeAlerte.GEL, "2026-12-11T03:00:00Z", -3.5, -3.0, "°C");

        service.alertesCritiques(parcelle, List.of(tardive, proche));

        ArgumentCaptor<MimeMessage> envoyes = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail, times(2)).send(envoyes.capture());
        MimeMessage premier = envoyes.getAllValues().getFirst();
        assertThat(premier.getSubject()).isEqualTo("SmartAgri : alerte météo critique, parcelle « Parcelle nord »");
        String contenu = contenu(premier);
        assertThat(contenu).contains("Ferme de Sousse", "Gel, 11/12/2026 à 03:00 UTC", "-3,5 °C (seuil critique ≤ -3,0 °C)",
                "http://localhost:4200/alertes");
        // Les échéances sont listées dans l'ordre chronologique.
        assertThat(contenu.indexOf("03:00 UTC")).isLessThan(contenu.indexOf("06:00 UTC"));
        assertThat(envoyes.getAllValues().get(1).getRecipients(Message.RecipientType.TO)[0].toString())
                .isEqualTo("ayoub@example.test");
    }

    @Test
    void aucuneAlerteOuAucunePersonneAffecteeAucunEMail() {
        service.alertesCritiques(parcelle, List.of());
        service.alertesCritiques(parcelle,
                List.of(alerte(TypeAlerte.CHALEUR, "2026-12-11T12:00:00Z", 41.0, 40.0, "°C")));

        verify(mail, never()).send(any(MimeMessage.class));
    }

    private Diagnostic diagnostic(String commentaire) {
        Plantation plantation = Plantation.builder().id(9L).parcelle(parcelle)
                .variete(Variete.builder().nom("Rio Grande").culture(Culture.builder().nom("Tomate").build()).build())
                .build();
        Diagnostic diagnostic = Diagnostic.builder().id(12L).plantation(plantation).auteur(agriculteur)
                .dateDemande(DEMANDE).build();
        diagnostic.enregistrerAvis(DecisionAvisDiagnostic.CORRIGE, "Mildiou", commentaire, null, agronome,
                DEMANDE.plusSeconds(3600));
        return diagnostic;
    }

    private Alerte alerte(TypeAlerte type, String date, double valeur, double seuil, String unite) {
        return Alerte.builder().parcelle(parcelle).type(type).niveau(NiveauAlerte.CRITIQUE)
                .datePrevision(Instant.parse(date)).valeur(valeur).seuil(seuil).unite(unite).build();
    }

    private MimeMessage envoye() {
        ArgumentCaptor<MimeMessage> envoye = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(envoye.capture());
        return envoye.getValue();
    }

    private static String contenu(MimeMessage message) throws Exception {
        // On vérifie que le message se sérialise, puis on relit ses parties décodées.
        message.saveChanges();
        message.writeTo(new ByteArrayOutputStream());
        return decoder(message.getContent());
    }

    private static String decoder(Object contenu) throws Exception {
        if (contenu instanceof String texte) return texte;
        if (contenu instanceof jakarta.mail.Multipart parties) {
            StringBuilder resultat = new StringBuilder();
            for (int i = 0; i < parties.getCount(); i++) {
                resultat.append(decoder(parties.getBodyPart(i).getContent())).append('\n');
            }
            return resultat.toString();
        }
        return "";
    }

    private static UserRepresentation compte(boolean actif) {
        UserRepresentation compte = new UserRepresentation();
        compte.setEnabled(actif);
        return compte;
    }
}

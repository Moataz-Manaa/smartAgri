package com.example.backend;

import com.example.backend.entity.Affectation;
import com.example.backend.entity.Alerte;
import com.example.backend.entity.Culture;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Exploitation;
import com.example.backend.entity.Notification;
import com.example.backend.entity.Parcelle;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.entity.Variete;
import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.NiveauAlerte;
import com.example.backend.enums.Role;
import com.example.backend.enums.TypeAlerte;
import com.example.backend.enums.TypeNotification;
import com.example.backend.repository.AffectationRepository;
import com.example.backend.repository.ExploitationRepository;
import com.example.backend.repository.NotificationRepository;
import com.example.backend.repository.ParcelleRepository;
import com.example.backend.repository.UtilisateurRepository;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.NotificationService;
import com.example.backend.service.TokenService;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Notifications dans l'application : création sur les événements métier et lecture par compte. */
@ActiveProfiles("test")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:smartagri-notifications;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class NotificationIT {
    @Autowired MockMvc api;
    @Autowired NotificationService service;
    @Autowired NotificationRepository notifications;
    @Autowired AffectationRepository affectations;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired ParcelleRepository parcelles;
    @Autowired ExploitationRepository exploitations;
    @MockitoBean TokenService tokens;
    @MockitoBean CompteKeycloakService comptes;
    Utilisateur agriculteur;
    Utilisateur agronome;
    Utilisateur autreAgronome;
    Parcelle parcelle;

    @BeforeEach
    void preparer() throws Exception {
        notifications.deleteAll();
        affectations.deleteAll();
        parcelles.deleteAll();
        exploitations.deleteAll();
        utilisateurs.deleteAll();
        Exploitation exploitation = exploitations.saveAndFlush(Exploitation.builder().code("EXP-NOTIF")
                .nom("Ferme de Sousse").latitude(35.8).longitude(10.6).build());
        parcelle = parcelles.saveAndFlush(Parcelle.builder().code("PAR-NOTIF").nom("Parcelle nord")
                .superficie(2.0).exploitation(exploitation).build());
        agriculteur = identite("AGRI", Role.AGRICULTEUR);
        agronome = identite("AGRO", Role.AGRONOME);
        autreAgronome = identite("AGRO2", Role.AGRONOME);
        for (Utilisateur utilisateur : List.of(agriculteur, agronome, autreAgronome)) {
            affectations.saveAndFlush(Affectation.builder().utilisateur(utilisateur).parcelle(parcelle).build());
        }
    }

    @Test
    void unePhotoEnvoyeePrevientSeulementLesAgronomesAffectes() {
        service.diagnosticAExaminer(diagnostic());

        assertThat(notifications.findAll()).extracting(Notification::getKeycloakId)
                .containsExactlyInAnyOrder("compte-AGRO", "compte-AGRO2");
        Notification notification = notifications.findAll().getFirst();
        assertThat(notification.getType()).isEqualTo(TypeNotification.DIAGNOSTIC_A_EXAMINER);
        assertThat(notification.getLien()).isEqualTo("/diagnostics/12");
        assertThat(notification.getMessage())
                .isEqualTo("Test AGRI a envoyé une photo pour la plantation « Tomate Marmande » de la parcelle « Parcelle nord ».");
    }

    @Test
    void lAvisPrevientLAuteurEtRetireLaPhotoDesAutresAgronomes() {
        service.diagnosticAExaminer(diagnostic());
        Diagnostic examine = diagnostic();
        examine.enregistrerAvis(DecisionAvisDiagnostic.CORRIGE, "Mildiou", "Taches typiques", null, agronome,
                Instant.now());

        service.avisDiagnosticDonne(examine);

        List<Notification> pourAgriculteur = notifications.findAll().stream()
                .filter(n -> n.getKeycloakId().equals("compte-AGRI")).toList();
        assertThat(pourAgriculteur).singleElement().satisfies(n -> {
            assertThat(n.getType()).isEqualTo(TypeNotification.AVIS_DIAGNOSTIC);
            assertThat(n.getMessage()).isEqualTo("Test AGRO : résultat corrigé (Mildiou), plantation « Tomate Marmande ».");
            assertThat(n.getDateLecture()).isNull();
        });
        assertThat(notifications.findAll()).filteredOn(n -> n.getType() == TypeNotification.DIAGNOSTIC_A_EXAMINER)
                .hasSize(2).allSatisfy(n -> assertThat(n.getDateLecture()).isNotNull());
    }

    @Test
    void lesAlertesCritiquesDUnCalculDonnentUneNotificationParPersonne() {
        service.alertesCritiques(parcelle, List.of(
                alerte(5L, TypeAlerte.GEL, "2026-12-11T06:00:00Z"),
                alerte(4L, TypeAlerte.GEL, "2026-12-11T03:00:00Z")));

        assertThat(notifications.findAll()).hasSize(3).allSatisfy(n -> {
            assertThat(n.getType()).isEqualTo(TypeNotification.ALERTE_CRITIQUE);
            assertThat(n.getMessage()).isEqualTo(
                    "Parcelle « Parcelle nord » : gel (2 échéances), à partir du 11/12/2026 à 03:00 UTC.");
            assertThat(n.getLien()).isEqualTo("/alertes");
        });

        notifications.deleteAll();
        service.alertesCritiques(parcelle, List.of(alerte(7L, TypeAlerte.CHALEUR, "2026-12-11T12:00:00Z")));
        assertThat(notifications.findAll()).allSatisfy(n -> assertThat(n.getLien()).isEqualTo("/alertes/7"));
    }

    @Test
    void sansReponseDeKeycloakLaPhotoResteEnregistreeSansNotification() {
        when(comptes.consulterRole("compte-AGRO")).thenThrow(new IllegalStateException("Keycloak indisponible"));

        assertThatCode(() -> service.diagnosticAExaminer(diagnostic())).doesNotThrowAnyException();

        assertThat(notifications.findAll()).extracting(Notification::getKeycloakId).containsExactly("compte-AGRO2");
    }

    @Test
    void chaqueCompteNeVoitEtNeMarqueQueSesNotifications() throws Exception {
        service.diagnosticAExaminer(diagnostic());
        Long notificationAgro2 = notifications.findAll().stream()
                .filter(n -> n.getKeycloakId().equals("compte-AGRO2")).findFirst().orElseThrow().getId();

        api.perform(get("/api/notifications/compteur").header("Authorization", "Bearer AGRO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nonLues").value(1));
        api.perform(get("/api/notifications/pagination").header("Authorization", "Bearer AGRO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.contenu", hasSize(1)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Diagnostic à examiner"))
                .andExpect(jsonPath("$.contenu[0].lien").value("/diagnostics/12"));
        api.perform(get("/api/notifications/compteur").header("Authorization", "Bearer AGRI"))
                .andExpect(jsonPath("$.nonLues").value(0));

        // La notification d'un autre compte est introuvable.
        api.perform(put("/api/notifications/" + notificationAgro2 + "/lecture").header("Authorization", "Bearer AGRO"))
                .andExpect(status().isNotFound());
        api.perform(put("/api/notifications/lecture").header("Authorization", "Bearer AGRO"))
                .andExpect(status().isNoContent());
        api.perform(get("/api/notifications/compteur").header("Authorization", "Bearer AGRO"))
                .andExpect(jsonPath("$.nonLues").value(0));
        api.perform(put("/api/notifications/" + notificationAgro2 + "/lecture").header("Authorization", "Bearer AGRO2"))
                .andExpect(status().isNoContent());
        assertThat(notifications.findById(notificationAgro2).orElseThrow().getDateLecture()).isNotNull();
    }

    @Test
    void lesNotificationsDemandentUneConnexion() throws Exception {
        api.perform(get("/api/notifications/compteur")).andExpect(status().isUnauthorized());
    }

    private Diagnostic diagnostic() {
        Plantation plantation = Plantation.builder().id(9L).parcelle(parcelle)
                .variete(Variete.builder().nom("Marmande").culture(Culture.builder().nom("Tomate").build()).build())
                .build();
        return Diagnostic.builder().id(12L).plantation(plantation).auteur(agriculteur).dateDemande(Instant.now()).build();
    }

    private Alerte alerte(Long id, TypeAlerte type, String date) {
        return Alerte.builder().id(id).parcelle(parcelle).type(type).niveau(NiveauAlerte.CRITIQUE)
                .datePrevision(Instant.parse(date)).build();
    }

    private Utilisateur identite(String nom, Role role) throws Exception {
        String keycloakId = "compte-" + nom;
        when(tokens.verifier(nom)).thenReturn(new JWTClaimsSet.Builder().subject(keycloakId).build());
        when(comptes.consulterRole(keycloakId)).thenReturn(role);
        UserRepresentation compte = new UserRepresentation();
        compte.setEnabled(true);
        when(comptes.consulter(keycloakId)).thenReturn(compte);
        return utilisateurs.saveAndFlush(Utilisateur.builder().keycloakId(keycloakId).nom(nom).prenom("Test")
                .email(nom.toLowerCase() + "@example.test").build());
    }
}

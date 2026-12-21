package com.example.backend;

import com.example.backend.dto.utilisateur.UtilisateurCreationRequest;
import com.example.backend.dto.utilisateur.UtilisateurResponse;
import com.example.backend.entity.Utilisateur;
import com.example.backend.enums.Role;
import com.example.backend.repository.UtilisateurRepository;
import com.example.backend.service.AutorisationService;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.impl.UtilisateurServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Invitation par e-mail : l'administrateur ne choisit plus le mot de passe. */
class InvitationTests {

    private UtilisateurRepository repository;
    private CompteKeycloakService keycloak;
    private UtilisateurServiceImpl service;

    @BeforeEach
    void preparer() {
        repository = mock(UtilisateurRepository.class);
        keycloak = mock(CompteKeycloakService.class);
        service = new UtilisateurServiceImpl(repository, keycloak, mock(AutorisationService.class));

        when(keycloak.creer(any())).thenReturn("kc-1");
        when(keycloak.consulter("kc-1")).thenReturn(compte(false));
        when(repository.saveAndFlush(any())).thenAnswer(appel -> {
            Utilisateur utilisateur = appel.getArgument(0);
            utilisateur.setId(7L);
            return utilisateur;
        });
    }

    @Test
    void creationEnvoieLInvitation() {
        UtilisateurResponse response = service.creer(demande());

        verify(keycloak).changerActivation("kc-1", true);
        verify(keycloak).envoyerInvitation("kc-1");
        assertThat(response.getInvitationEnvoyee()).isTrue();
        assertThat(response.isActif()).isTrue();
    }

    @Test
    void echecDeLEnvoiConserveLeCompte() {
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMTP"))
                .when(keycloak).envoyerInvitation("kc-1");

        UtilisateurResponse response = service.creer(demande());

        assertThat(response.getInvitationEnvoyee()).isFalse();
        assertThat(response.getId()).isEqualTo(7L);
        verify(keycloak, never()).supprimer(anyString());
    }

    @Test
    void renvoiRefusePourUnCompteDesactive() {
        when(repository.findById(7L)).thenReturn(Optional.of(utilisateur()));
        when(keycloak.consulter("kc-1")).thenReturn(compte(false));

        assertThatThrownBy(() -> service.envoyerInvitation(7L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(keycloak, never()).envoyerInvitation(anyString());
    }

    @Test
    void renvoiPourUnCompteActif() {
        when(repository.findById(7L)).thenReturn(Optional.of(utilisateur()));
        when(keycloak.consulter("kc-1")).thenReturn(compte(true));

        service.envoyerInvitation(7L);

        verify(keycloak).envoyerInvitation("kc-1");
    }

    private UtilisateurCreationRequest demande() {
        UtilisateurCreationRequest demande = new UtilisateurCreationRequest();
        demande.setUsername("nouvel.agriculteur");
        demande.setNom("Ali");
        demande.setPrenom("Ahmed");
        demande.setEmail("Ahmed@Example.test");
        demande.setRole(Role.AGRICULTEUR);
        return demande;
    }

    private Utilisateur utilisateur() {
        return Utilisateur.builder().id(7L).keycloakId("kc-1").nom("Ali").prenom("Ahmed")
                .email("ahmed@example.test").build();
    }

    private UserRepresentation compte(boolean actif) {
        UserRepresentation compte = new UserRepresentation();
        compte.setUsername("nouvel.agriculteur");
        compte.setEnabled(actif);
        return compte;
    }
}

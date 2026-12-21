package com.example.backend.fonctionnel;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.ProtocolMapperRepresentation;
import org.keycloak.representations.idm.UserRepresentation;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.backend.fonctionnel.StackDeployee.*;
import static org.assertj.core.api.Assertions.assertThat;

// Scénario fonctionnel 2 : un vrai jeton Keycloak ouvre l'API selon le rôle du compte.
// Le test crée un client et deux comptes temporaires dans Keycloak, puis les supprime.
// Il ne crée aucune donnée métier : les données de la base déployée restent intactes.
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Scénario 2 : connexion Keycloak et droits selon le rôle")
class ControleAccesFT {
    private final String suffixe = UUID.randomUUID().toString().substring(0, 8);
    private final String clientRecette = "smartagri-recette-ft-" + suffixe;
    private final List<String> comptesCrees = new ArrayList<>();
    private Keycloak administration;
    private RealmResource realm;
    private String idClientRecette;
    private String jetonAdministrateur;
    private String jetonAgriculteur;

    @BeforeAll
    void preparerComptes() throws Exception {
        administration = KeycloakBuilder.builder().serverUrl(KEYCLOAK).realm("master").clientId("admin-cli")
                .grantType(OAuth2Constants.PASSWORD)
                .username(obligatoire("KC_BOOTSTRAP_ADMIN_USERNAME"))
                .password(obligatoire("KC_BOOTSTRAP_ADMIN_PASSWORD")).build();
        realm = administration.realm("smartagri");
        idClientRecette = creerClientRecette();
        String motDePasse = UUID.randomUUID().toString();
        creerCompte("ft-admin-" + suffixe, "ADMIN", motDePasse);
        creerCompte("ft-agriculteur-" + suffixe, "AGRICULTEUR", motDePasse);
        jetonAdministrateur = jeton(clientRecette, "ft-admin-" + suffixe, motDePasse);
        jetonAgriculteur = jeton(clientRecette, "ft-agriculteur-" + suffixe, motDePasse);
    }

    @AfterAll
    void supprimerComptes() {
        if (realm != null) {
            comptesCrees.forEach(id -> realm.users().get(id).remove());
            if (idClientRecette != null) realm.clients().get(idClientRecette).remove();
        }
        if (administration != null) administration.close();
    }

    @Test
    @DisplayName("L'administrateur connecté consulte le catalogue des cultures")
    void lAdministrateurConsulteLeCatalogue() throws Exception {
        HttpResponse<String> reponse = get(BACKEND + "/api/cultures", jetonAdministrateur);
        assertThat(reponse.statusCode()).isEqualTo(200);
        JsonNode cultures = lireJson(reponse);
        assertThat(cultures.isArray()).isTrue();
    }

    @Test
    @DisplayName("L'agriculteur connecté ne peut pas créer d'exploitation, réservée à l'administrateur")
    void lAgriculteurNePeutPasCreerDExploitation() throws Exception {
        String exploitation = """
                {"nom": "Recette fonctionnelle %s", "superficie": 1.5}""".formatted(suffixe);
        HttpResponse<String> reponse = postJson(BACKEND + "/api/exploitations", jetonAgriculteur, exploitation);
        assertThat(reponse.statusCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("L'agriculteur connecté n'accède pas à la gestion des utilisateurs")
    void lAgriculteurNAccedePasAuxUtilisateurs() throws Exception {
        assertThat(get(BACKEND + "/api/utilisateurs/pagination?page=0&taille=5", jetonAgriculteur).statusCode()).isEqualTo(403);
    }

    // Client public temporaire avec connexion directe : le client Angular, lui, ne l'autorise pas.
    private String creerClientRecette() {
        ClientRepresentation client = new ClientRepresentation();
        client.setClientId(clientRecette);
        client.setEnabled(true);
        client.setPublicClient(true);
        client.setDirectAccessGrantsEnabled(true);
        client.setStandardFlowEnabled(false);
        client.setProtocol("openid-connect");
        ProtocolMapperRepresentation audience = new ProtocolMapperRepresentation();
        audience.setName("audience-smartagri-api");
        audience.setProtocol("openid-connect");
        audience.setProtocolMapper("oidc-audience-mapper");
        audience.setConfig(Map.of("included.custom.audience", "smartagri-api", "access.token.claim", "true"));
        client.setProtocolMappers(List.of(audience));
        try (Response reponse = realm.clients().create(client)) {
            assertThat(reponse.getStatus()).isEqualTo(201);
            return CreatedResponseUtil.getCreatedId(reponse);
        }
    }

    private void creerCompte(String identifiant, String role, String motDePasse) {
        UserRepresentation compte = new UserRepresentation();
        compte.setUsername(identifiant);
        compte.setFirstName("Recette");
        compte.setLastName("Fonctionnelle");
        compte.setEmail(identifiant + "@example.test");
        compte.setEmailVerified(true);
        compte.setEnabled(true);
        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(motDePasse);
        credential.setTemporary(false);
        compte.setCredentials(List.of(credential));
        try (Response reponse = realm.users().create(compte)) {
            assertThat(reponse.getStatus()).isEqualTo(201);
            String id = CreatedResponseUtil.getCreatedId(reponse);
            comptesCrees.add(id);
            realm.users().get(id).roles().realmLevel().add(List.of(realm.roles().get(role).toRepresentation()));
        }
    }
}

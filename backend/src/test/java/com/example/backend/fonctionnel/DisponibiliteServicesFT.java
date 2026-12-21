package com.example.backend.fonctionnel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static com.example.backend.fonctionnel.StackDeployee.*;
import static org.assertj.core.api.Assertions.assertThat;

// Scénario fonctionnel 1 : après le déploiement, l'application est utilisable et l'API est protégée.
@DisplayName("Scénario 1 : services déployés disponibles et API protégée")
class DisponibiliteServicesFT {

    @Test
    @DisplayName("Le backend se déclare en bon état")
    void leBackendEstEnBonEtat() throws Exception {
        HttpResponse<String> reponse = get(BACKEND + "/actuator/health");
        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(lireJson(reponse).get("status").asText()).isEqualTo("UP");
    }

    @Test
    @DisplayName("Le frontend sert la page de connexion de l'application Angular")
    void leFrontendServiceLaPageDeConnexion() throws Exception {
        HttpResponse<String> reponse = get(FRONTEND + "/connexion");
        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.body()).contains("<app-root");
    }

    @Test
    @DisplayName("Le realm SmartAgri est publié par Keycloak")
    void leRealmEstPublie() throws Exception {
        HttpResponse<String> reponse = get(KEYCLOAK + "/realms/smartagri/.well-known/openid-configuration");
        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(lireJson(reponse).get("issuer").asText()).endsWith("/realms/smartagri");
    }

    @Test
    @DisplayName("L'API refuse une requête sans jeton, ou avec un jeton invalide")
    void lApiRefuseLesRequetesNonAuthentifiees() throws Exception {
        assertThat(get(BACKEND + "/api/cultures").statusCode()).isEqualTo(401);
        assertThat(get(BACKEND + "/api/cultures", "jeton-invalide").statusCode()).isEqualTo(401);
    }
}

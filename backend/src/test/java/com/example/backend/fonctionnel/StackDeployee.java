package com.example.backend.fonctionnel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// Adresses de la stack lancée par docker compose (stage « Déploiement » de Jenkins).
// Les tests fonctionnels l'appellent comme un navigateur : par HTTP, sans contexte Spring.
final class StackDeployee {
    static final String BACKEND = variable("SMARTAGRI_FT_BACKEND_URL", "http://127.0.0.1:8081");
    static final String FRONTEND = variable("SMARTAGRI_FT_FRONTEND_URL", "http://127.0.0.1:4200");
    static final String KEYCLOAK = variable("SMARTAGRI_FT_KEYCLOAK_URL", "http://127.0.0.1:8082");
    static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    private StackDeployee() {
    }

    static HttpResponse<String> get(String url) throws Exception {
        return get(url, null);
    }

    static HttpResponse<String> get(String url, String jeton) throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).GET();
        if (jeton != null) requete.header("Authorization", "Bearer " + jeton);
        return CLIENT.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    static HttpResponse<String> postJson(String url, String jeton, String corps) throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + jeton)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps)).build();
        return CLIENT.send(requete, HttpResponse.BodyHandlers.ofString());
    }

    // Jeton d'accès obtenu auprès du vrai Keycloak, comme le ferait une application cliente.
    static String jeton(String clientId, String utilisateur, String motDePasse) throws Exception {
        String formulaire = "grant_type=password&client_id=" + encoder(clientId)
                + "&username=" + encoder(utilisateur) + "&password=" + encoder(motDePasse);
        HttpRequest requete = HttpRequest.newBuilder(
                        URI.create(KEYCLOAK + "/realms/smartagri/protocol/openid-connect/token"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build();
        HttpResponse<String> reponse = CLIENT.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IllegalStateException("Keycloak refuse le jeton (" + reponse.statusCode() + ")");
        }
        return JSON.readTree(reponse.body()).get("access_token").asText();
    }

    static JsonNode lireJson(HttpResponse<String> reponse) throws Exception {
        return JSON.readTree(reponse.body());
    }

    static String obligatoire(String nom) {
        String valeur = System.getenv(nom);
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException("Variable absente pour les tests fonctionnels : " + nom);
        }
        return valeur;
    }

    private static String variable(String nom, String defaut) {
        String valeur = System.getenv(nom);
        return valeur == null || valeur.isBlank() ? defaut : valeur.replaceAll("/+$", "");
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }
}

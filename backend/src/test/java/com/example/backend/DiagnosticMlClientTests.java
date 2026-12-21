package com.example.backend;

import com.example.backend.dto.diagnostic.DiagnosticMlResponse;
import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import com.example.backend.service.DiagnosticMlClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosticMlClientTests {
    private static final String RESULTAT_VALIDE = """
            {"statut":"A_EXAMINER","categorie":"Septoriose","score":0.87,"version_modele":"mobilenetv2-v1-epoque23"}
            """;
    private HttpServer serveur;
    private DiagnosticMlClient client;
    private volatile String requete;
    private volatile String typeRequete;
    private volatile String methode;
    private volatile String reponse = RESULTAT_VALIDE;
    private volatile int statutHttp = 200;
    private volatile long delaiMillis;

    @BeforeEach
    void demarrer() throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/diagnostic", echange -> {
            try (echange) {
                methode = echange.getRequestMethod();
                typeRequete = echange.getRequestHeaders().getFirst("Content-Type");
                requete = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                if (delaiMillis > 0) {
                    Thread.sleep(delaiMillis);
                }
                byte[] contenu = reponse.getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().set("Content-Type", "application/json");
                echange.sendResponseHeaders(statutHttp, contenu.length);
                echange.getResponseBody().write(contenu);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });
        serveur.start();
        client = new DiagnosticMlClient("http://127.0.0.1:" + serveur.getAddress().getPort(), 1, 1);
    }

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    @Test
    void envoieLaPhotoEtLaCultureEnMultipartEtDecodeLaReponse() {
        DiagnosticMlResponse resultat = analyser();

        assertThat(methode).isEqualTo("POST");
        assertThat(typeRequete).startsWith("multipart/form-data;boundary=");
        assertThat(requete).contains("name=\"culture\"", "Blé", "name=\"photo\"", "filename=\"photo-42.png\"",
                "image/png", "contenu-test");
        assertThat(resultat.getStatut()).isEqualTo(StatutAnalyseDiagnostic.A_EXAMINER);
        assertThat(resultat.getCategorie()).isEqualTo("Septoriose");
        assertThat(resultat.getScore()).isEqualTo(0.87);
        assertThat(resultat.getVersionModele()).isEqualTo("mobilenetv2-v1-epoque23");
    }

    @Test
    void conserveLesStatutsMetierSansProposition() {
        reponse = """
                {"statut":"RESULTAT_INCERTAIN","categorie":null,"score":0.42,"version_modele":"v1"}
                """;
        DiagnosticMlResponse incertaine = analyser();
        assertThat(incertaine.getStatut()).isEqualTo(StatutAnalyseDiagnostic.RESULTAT_INCERTAIN);
        assertThat(incertaine.getScore()).isEqualTo(0.42);

        reponse = """
                {"statut":"CULTURE_NON_COUVERTE","categorie":null,"score":null,"version_modele":"v1"}
                """;
        DiagnosticMlResponse nonCouverte = analyser();
        assertThat(nonCouverte.getStatut()).isEqualTo(StatutAnalyseDiagnostic.CULTURE_NON_COUVERTE);
        assertThat(nonCouverte.getCategorie()).isNull();
    }

    @Test
    void traiteLesReponsesInvalidesEtLeCode503CommeUnePanne() {
        for (String corps : new String[]{"{}", "texte invalide", RESULTAT_VALIDE.replace("0.87", "1.2")}) {
            reponse = corps;
            assertThat(analyser().getStatut()).isEqualTo(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE);
        }
        statutHttp = 503;
        assertThat(analyser().getStatut()).isEqualTo(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE);
    }

    @Test
    void conserveUnResultatIndisponibleSiFastApiEstArrete() {
        serveur.stop(0);
        serveur = null;
        assertThat(analyser().getStatut()).isEqualTo(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE);
    }

    @Test
    void appliqueLeDelaiDeLecture() {
        delaiMillis = 2_500;
        assertThat(analyser().getStatut()).isEqualTo(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE);
    }

    private DiagnosticMlResponse analyser() {
        return client.analyser("Blé", "photo-42.png",
                new PhotoDiagnosticResponse(MediaType.IMAGE_PNG, "contenu-test".getBytes(StandardCharsets.UTF_8)));
    }
}

package com.example.backend.service;

import com.example.backend.dto.diagnostic.DiagnosticMlResponse;
import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@Slf4j
public class DiagnosticMlClient {
    private final RestClient restClient;

    public DiagnosticMlClient(
            @Value("${app.diagnostic.ml-url:${SMARTAGRI_ML_URL:http://127.0.0.1:8000}}") String url,
            @Value("${app.diagnostic.ml-connexion-secondes:2}") int connexionSecondes,
            @Value("${app.diagnostic.ml-lecture-secondes:8}") int lectureSecondes) {
        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(connexionSecondes))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(lectureSecondes));
        restClient = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public DiagnosticMlResponse analyser(String culture, String nomPhoto, PhotoDiagnosticResponse photo) {
        MultipartBodyBuilder formulaire = new MultipartBodyBuilder();
        formulaire.part("culture", culture).contentType(new MediaType("text", "plain", StandardCharsets.UTF_8));
        formulaire.part("photo", new ByteArrayResource(photo.getContenu()))
                .filename(nomPhoto).contentType(photo.getType());

        try {
            DiagnosticMlResponse resultat = restClient.post().uri("/diagnostic")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(formulaire.build())
                    .retrieve()
                    .body(DiagnosticMlResponse.class);
            if (estValide(resultat)) {
                return resultat;
            }
            log.warn("Réponse du service ML incomplète ou incohérente");
        } catch (RestClientException exception) {
            log.warn("Service ML indisponible ({})", exception.getClass().getSimpleName());
        }
        return new DiagnosticMlResponse(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE, null, null, null);
    }

    private boolean estValide(DiagnosticMlResponse resultat) {
        if (resultat == null || resultat.getStatut() == null
                || resultat.getVersionModele() == null || resultat.getVersionModele().isBlank()
                || resultat.getVersionModele().length() > 100) {
            return false;
        }
        Double score = resultat.getScore();
        if (score != null && (!Double.isFinite(score) || score < 0 || score > 1)) {
            return false;
        }
        String categorie = resultat.getCategorie();
        return switch (resultat.getStatut()) {
            case A_EXAMINER -> categorie != null && !categorie.isBlank() && categorie.length() <= 255 && score != null;
            case RESULTAT_INCERTAIN -> categorie == null;
            case CULTURE_NON_COUVERTE -> categorie == null && score == null;
            default -> false;
        };
    }
}

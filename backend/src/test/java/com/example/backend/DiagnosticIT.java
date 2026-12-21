package com.example.backend;

import com.example.backend.dto.diagnostic.AvisDiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticMlResponse;
import com.example.backend.dto.diagnostic.DiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticResponse;
import com.example.backend.entity.Affectation;
import com.example.backend.entity.Campagne;
import com.example.backend.entity.Culture;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Exploitation;
import com.example.backend.entity.Parcelle;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.entity.Variete;
import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.Role;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import com.example.backend.enums.StatutCampagne;
import com.example.backend.enums.StatutPlantation;
import com.example.backend.repository.DiagnosticRepository;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.DiagnosticMlClient;
import com.example.backend.service.DiagnosticService;
import com.example.backend.service.TokenService;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:smartagri-diagnostic-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "server.address=127.0.0.1",
        "spring.servlet.multipart.max-file-size=5MB",
        "spring.servlet.multipart.max-request-size=6MB"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class DiagnosticIT {
    @TempDir static Path dossierPhotos;
    @Autowired DiagnosticService diagnosticService;
    @Autowired DiagnosticRepository diagnostics;
    @Autowired EntityManager entityManager;
    @Autowired MockMvc api;
    @Value("${local.server.port}") int port;
    @MockitoBean TokenService tokens;
    @MockitoBean CompteKeycloakService comptes;
    @MockitoBean DiagnosticMlClient clientMl;

    private Utilisateur auteur;
    private Parcelle parcelle;
    private DiagnosticRequest demande;

    @DynamicPropertySource
    static void configurerPhotos(DynamicPropertyRegistry registre) {
        registre.add("SMARTAGRI_DIAGNOSTIC_PHOTOS_DIR", () -> dossierPhotos.toString());
    }

    @BeforeEach
    void preparer() {
        auteur = Utilisateur.builder()
                .keycloakId("diagnostic-agriculteur").nom("Auteur").prenom("Test")
                .email("diagnostic@example.test").build();
        entityManager.persist(auteur);
        Exploitation exploitation = Exploitation.builder()
                .code("EXP-DIAGNOSTIC-TEST").nom("Exploitation").build();
        entityManager.persist(exploitation);
        parcelle = Parcelle.builder().code("PAR-DIAGNOSTIC-TEST").nom("Parcelle")
                .exploitation(exploitation).superficie(2.0).build();
        entityManager.persist(parcelle);

        Culture culture = Culture.builder().nom("Tomate diagnostic").nomNormalise("tomate diagnostic").build();
        entityManager.persist(culture);
        Variete variete = Variete.builder().culture(culture).nom("Roma").nomNormalise("roma").build();
        entityManager.persist(variete);
        LocalDate aujourdHui = LocalDate.now();
        Campagne campagne = Campagne.builder().nom("Campagne diagnostic").nomNormalise("campagne diagnostic")
                .dateDebut(aujourdHui.minusDays(30)).dateFin(aujourdHui.plusDays(30))
                .statut(StatutCampagne.EN_COURS).parcelles(List.of(parcelle)).build();
        entityManager.persist(campagne);
        Plantation plantation = Plantation.builder().parcelle(parcelle).campagne(campagne).variete(variete)
                .datePlantation(aujourdHui.minusDays(10)).superficie(1.0)
                .statut(StatutPlantation.EN_COURS).build();
        entityManager.persist(plantation);

        demande = new DiagnosticRequest();
        demande.setPlantationId(plantation.getId());
        when(clientMl.analyser(anyString(), anyString(), any()))
                .thenReturn(new DiagnosticMlResponse(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE, null, null, null));
    }

    @Test
    void enregistreLaPlantationEtLIdentiteDeLUtilisateurConnecte() throws IOException {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        MockMultipartFile photo = photo("jpeg");
        when(clientMl.analyser(eq("Tomate diagnostic"), anyString(), any()))
                .thenReturn(new DiagnosticMlResponse(StatutAnalyseDiagnostic.A_EXAMINER, "Septoriose", 0.8, "v1"));

        DiagnosticResponse response = diagnosticService.creer(demande, photo);
        entityManager.flush();
        entityManager.clear();

        Diagnostic diagnostic = diagnostics.findById(response.getId()).orElseThrow();
        assertThat(diagnostic.getPlantation().getId()).isEqualTo(demande.getPlantationId());
        assertThat(diagnostic.getAuteur().getId()).isEqualTo(auteur.getId());
        assertThat(diagnostic.getDateDemande()).isNotNull();
        assertThat(response.getPlantationId()).isEqualTo(demande.getPlantationId());
        assertThat(response.getAuteurNom()).isEqualTo(auteur.getNom());
        assertThat(response.getAuteurPrenom()).isEqualTo(auteur.getPrenom());
        assertThat(response.getDateDemande()).isNotNull();
        assertThat(diagnostic.getNomPhoto()).startsWith("photo-").endsWith(".jpg");
        assertThat(Files.readAllBytes(dossierPhotos.resolve(diagnostic.getNomPhoto()))).isEqualTo(photo.getBytes());
        assertThat(diagnostic.getStatutAnalyse()).isEqualTo(StatutAnalyseDiagnostic.A_EXAMINER);
        assertThat(diagnostic.getCategoriePredite()).isEqualTo("Septoriose");
        assertThat(diagnostic.getScore()).isEqualTo(0.8);
        assertThat(diagnostic.getVersionModele()).isEqualTo("v1");
        assertThat(response.getStatutAnalyse()).isEqualTo(diagnostic.getStatutAnalyse());
    }

    @Test
    void refuseUnAgriculteurSansAffectation() {
        connecter(Role.AGRICULTEUR);
        verifierRefus(HttpStatus.FORBIDDEN);
    }

    @Test
    void refuseUnAgronomeMemeAffecte() {
        connecter(Role.AGRONOME);
        affecter(auteur);
        verifierRefus(HttpStatus.FORBIDDEN);
    }

    @Test
    void refuseUnePlantationIntrouvable() {
        connecter(Role.AGRICULTEUR);
        demande.setPlantationId(Long.MAX_VALUE);
        verifierRefus(HttpStatus.NOT_FOUND);
    }

    @Test
    void protegeLeDetailLaListeEtLaPhotoApresRetraitDeLAffectation() throws Exception {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        byte[] png = photo("png").getBytes();
        MockMultipartFile photo = new MockMultipartFile("photo", "../feuille.jpg", "image/jpeg", png);
        DiagnosticResponse diagnostic = diagnosticService.creer(demande, photo);
        assertThat(diagnostics.findById(diagnostic.getId()).orElseThrow().getNomPhoto()).endsWith(".png");

        Utilisateur agronome = Utilisateur.builder().keycloakId("diagnostic-agronome").nom("Agronome").prenom("Test")
                .email("diagnostic-agronome@example.test").build();
        entityManager.persist(agronome);
        Affectation affectation = affecter(agronome);
        simulerCompte(agronome, Role.AGRONOME);
        String detail = "/api/diagnostics/" + diagnostic.getId();
        String liste = "/api/diagnostics/pagination?plantationId=" + demande.getPlantationId();
        String autorisation = "Bearer " + agronome.getKeycloakId();

        api.perform(get(detail + "/photo")).andExpect(status().isUnauthorized());
        api.perform(get(detail)).andExpect(status().isUnauthorized());
        api.perform(get(liste)).andExpect(status().isUnauthorized());
        api.perform(get(detail + "/photo").header("Authorization", autorisation))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(png))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        api.perform(get(detail).header("Authorization", autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statutAnalyse").value("MODELE_INDISPONIBLE"))
                .andExpect(header().string("Cache-Control", "no-store"));
        api.perform(get(liste).header("Authorization", autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        api.perform(multipart("/api/diagnostics").file(photo)
                        .param("plantationId", demande.getPlantationId().toString())
                        .header("Authorization", autorisation))
                .andExpect(status().isForbidden());

        entityManager.remove(affectation);
        entityManager.flush();
        for (String route : List.of(detail, liste, detail + "/photo")) {
            api.perform(get(route).header("Authorization", autorisation))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void creeEnMultipartEtPagineLesDiagnosticsDeLaPlantation() throws Exception {
        affecter(auteur);
        simulerCompte(auteur, Role.AGRICULTEUR);
        String autorisation = "Bearer " + auteur.getKeycloakId();
        Long plantationId = demande.getPlantationId();
        String premier = creerParApi(autorisation, plantationId);
        String second = creerParApi(autorisation, plantationId);

        Plantation source = entityManager.find(Plantation.class, plantationId);
        Plantation autre = Plantation.builder().parcelle(parcelle).campagne(source.getCampagne())
                .variete(source.getVariete()).datePlantation(source.getDatePlantation())
                .superficie(1.0).statut(StatutPlantation.EN_COURS).build();
        entityManager.persist(autre);
        entityManager.persist(Diagnostic.builder().plantation(autre).auteur(auteur).dateDemande(Instant.now()).build());
        entityManager.flush();
        entityManager.clear();

        api.perform(get(second).header("Authorization", autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plantationId").value(plantationId))
                .andExpect(jsonPath("$.auteurNom").value("Auteur"));
        String liste = "/api/diagnostics/pagination";
        api.perform(get(liste).header("Authorization", autorisation)
                        .param("plantationId", plantationId.toString()).param("taille", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.contenu.length()").value(1))
                .andExpect(jsonPath("$.contenu[0].id").value(idDuDiagnostic(second)));
        api.perform(get(liste).header("Authorization", autorisation)
                        .param("plantationId", plantationId.toString()).param("taille", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].id").value(idDuDiagnostic(premier)));
    }

    @Test
    void refuseLaCreationSansAffectationEtLesRequetesInvalides() throws Exception {
        simulerCompte(auteur, Role.AGRICULTEUR);
        String autorisation = "Bearer " + auteur.getKeycloakId();
        String plantationId = demande.getPlantationId().toString();
        MockMultipartFile photo = photo("png");
        api.perform(multipart("/api/diagnostics").file(photo).param("plantationId", plantationId)
                        .header("Authorization", autorisation))
                .andExpect(status().isForbidden());
        affecter(auteur);
        api.perform(multipart("/api/diagnostics").file(photo).header("Authorization", autorisation))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.plantationId").exists());
        api.perform(multipart("/api/diagnostics").param("plantationId", plantationId)
                        .header("Authorization", autorisation))
                .andExpect(status().isBadRequest());
        api.perform(get("/api/diagnostics/pagination").param("plantationId", plantationId).param("taille", "101")
                        .header("Authorization", autorisation))
                .andExpect(status().isBadRequest());
        api.perform(get("/api/diagnostics/" + Long.MAX_VALUE).header("Authorization", autorisation))
                .andExpect(status().isNotFound());
        assertThat(diagnostics.count()).isZero();
    }

    @Test
    void appliqueLePlafondDeCinqMoDansLeServeurHttp() throws Exception {
        simulerCompte(auteur, Role.AGRICULTEUR);
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5)).build()) {
            HttpResponse<String> limite = envoyerMultipart(client, 5 * 1024 * 1024);
            assertThat(limite.statusCode()).isEqualTo(404);
            assertThat(limite.body()).contains("Plantation introuvable");
            HttpResponse<String> tropGrande = envoyerMultipart(client, 5 * 1024 * 1024 + 1);
            assertThat(tropGrande.statusCode()).isEqualTo(413);
            assertThat(tropGrande.body()).contains("taille autorisée");
        }
    }

    private HttpResponse<String> envoyerMultipart(HttpClient client, int taille) throws Exception {
        String separateur = "SmartAgriTestMultipart";
        String debut = String.join("\r\n", "--" + separateur,
                "Content-Disposition: form-data; name=\"plantationId\"", "", Long.toString(Long.MAX_VALUE),
                "--" + separateur, "Content-Disposition: form-data; name=\"photo\"; filename=\"feuille.jpg\"",
                "Content-Type: image/jpeg", "", "");
        HttpRequest requete = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/diagnostics"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + auteur.getKeycloakId())
                .header("Content-Type", "multipart/form-data; boundary=" + separateur)
                .POST(HttpRequest.BodyPublishers.concat(HttpRequest.BodyPublishers.ofString(debut),
                        HttpRequest.BodyPublishers.ofByteArray(new byte[taille]),
                        HttpRequest.BodyPublishers.ofString("\r\n--" + separateur + "--\r\n")))
                .build();
        return client.send(requete, HttpResponse.BodyHandlers.ofString());
    }

    private String creerParApi(String autorisation, Long plantationId) throws Exception {
        return api.perform(multipart("/api/diagnostics").file(photo("jpeg"))
                        .param("plantationId", plantationId.toString()).param("auteurNom", "Autre nom")
                        .header("Authorization", autorisation))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.auteurNom").value("Auteur"))
                .andExpect(jsonPath("$.statutAnalyse").value("MODELE_INDISPONIBLE"))
                .andReturn().getResponse().getHeader("Location");
    }

    private long idDuDiagnostic(String route) {
        return Long.parseLong(route.substring(route.lastIndexOf('/') + 1));
    }

    @Test
    void refuseLesPhotosInvalidesSansCreerDeFichierNiDeDiagnostic() throws IOException {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        byte[] jpeg = photo("jpeg").getBytes();
        List<MockMultipartFile> invalides = List.of(
                new MockMultipartFile("photo", new byte[0]),
                new MockMultipartFile("photo", "fausse.jpg", "image/jpeg", new byte[]{1, 2, 3}),
                photo("gif"),
                new MockMultipartFile("photo", "tronquee.jpg", "image/jpeg", Arrays.copyOf(jpeg, jpeg.length - 20))
        );
        long avant = diagnostics.count();
        for (MockMultipartFile photo : invalides) {
            verifierRejetPhoto(photo, HttpStatus.BAD_REQUEST);
        }
        verifierRejetPhoto(new MockMultipartFile("photo", new byte[5 * 1024 * 1024 + 1]),
                HttpStatus.CONTENT_TOO_LARGE);
        assertThat(diagnostics.count()).isEqualTo(avant);
        try (Stream<Path> fichiers = Files.list(dossierPhotos)) {
            assertThat(fichiers).isEmpty();
        }
    }

    @Test
    void enleveLaPhotoSiLaTransactionEstAnnulee() throws IOException {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        DiagnosticResponse diagnostic = diagnosticService.creer(demande, photo("jpeg"));
        Path fichier = dossierPhotos.resolve(diagnostics.findById(diagnostic.getId()).orElseThrow().getNomPhoto());
        assertThat(fichier).exists();

        TestTransaction.flagForRollback();
        TestTransaction.end();

        assertThat(fichier).doesNotExist();
        assertThat(diagnostics.findById(diagnostic.getId())).isEmpty();
    }

    @Test
    void conserveLesDemandesIncertainesEtHorsCouverture() throws IOException {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        MockMultipartFile photo = photo("png");
        when(clientMl.analyser(anyString(), anyString(), any()))
                .thenReturn(new DiagnosticMlResponse(StatutAnalyseDiagnostic.RESULTAT_INCERTAIN, null, 0.41, "v1"))
                .thenReturn(new DiagnosticMlResponse(StatutAnalyseDiagnostic.CULTURE_NON_COUVERTE, null, null, "v1"));

        DiagnosticResponse incertaine = diagnosticService.creer(demande, photo);
        DiagnosticResponse nonCouverte = diagnosticService.creer(demande, photo);
        entityManager.flush();
        entityManager.clear();

        Diagnostic premier = diagnostics.findById(incertaine.getId()).orElseThrow();
        assertThat(premier.getStatutAnalyse()).isEqualTo(StatutAnalyseDiagnostic.RESULTAT_INCERTAIN);
        assertThat(premier.getCategoriePredite()).isNull();
        assertThat(premier.getScore()).isEqualTo(0.41);
        Diagnostic second = diagnostics.findById(nonCouverte.getId()).orElseThrow();
        assertThat(second.getStatutAnalyse()).isEqualTo(StatutAnalyseDiagnostic.CULTURE_NON_COUVERTE);
        assertThat(second.getScore()).isNull();
        assertThat(diagnosticService.consulterPhoto(premier.getId()).getContenu()).isEqualTo(photo.getBytes());
        assertThat(diagnosticService.consulterPhoto(second.getId()).getContenu()).isEqualTo(photo.getBytes());
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void enregistreAvantLAppelEtConserveLaPhotoEnCasDePanne() throws IOException {
        connecter(Role.AGRICULTEUR);
        affecter(auteur);
        TestTransaction.flagForCommit();
        TestTransaction.end();
        long avant = diagnostics.count();
        when(clientMl.analyser(eq("Tomate diagnostic"), anyString(), any())).thenAnswer(appel -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(diagnostics.count()).isEqualTo(avant + 1);
            assertThat(dossierPhotos.resolve(appel.getArgument(1, String.class))).exists();
            return new DiagnosticMlResponse(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE, null, null, null);
        });

        MockMultipartFile photo = photo("jpeg");
        DiagnosticResponse response = diagnosticService.creer(demande, photo);
        Diagnostic diagnostic = diagnostics.findById(response.getId()).orElseThrow();
        try {
            assertThat(diagnostic.getStatutAnalyse()).isEqualTo(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE);
            assertThat(response.getVersionModele()).isNull();
            assertThat(diagnosticService.consulterPhoto(diagnostic.getId()).getContenu()).isEqualTo(photo.getBytes());
        } finally {
            Files.deleteIfExists(dossierPhotos.resolve(diagnostic.getNomPhoto()));
        }
    }

    @Test
    void lAgronomeAffecteConfirmeSansModifierLaPredictionInitiale() throws IOException {
        DiagnosticResponse cree = creerAvecProposition("Septoriose", 0.8);
        Utilisateur agronome = creerAgronome();
        affecter(agronome);
        connecterComme(agronome, Role.AGRONOME);

        Instant avant = Instant.now();
        DiagnosticResponse response = diagnosticService.donnerAvis(cree.getId(),
                avis(DecisionAvisDiagnostic.CONFIRME, "Autre", "  Taches typiques.  ", "  "));
        entityManager.flush();
        entityManager.clear();

        Diagnostic diagnostic = diagnostics.findById(cree.getId()).orElseThrow();
        assertThat(diagnostic.getDecisionAvis()).isEqualTo(DecisionAvisDiagnostic.CONFIRME);
        assertThat(diagnostic.getCategorieRetenue()).isEqualTo("Septoriose");
        assertThat(diagnostic.getCommentaireAvis()).isEqualTo("Taches typiques.");
        assertThat(diagnostic.getRecommandation()).isNull();
        assertThat(diagnostic.getAuteurAvis().getId()).isEqualTo(agronome.getId());
        assertThat(diagnostic.getDateAvis()).isAfterOrEqualTo(avant);
        assertThat(diagnostic.getStatutAnalyse()).isEqualTo(StatutAnalyseDiagnostic.A_EXAMINER);
        assertThat(diagnostic.getCategoriePredite()).isEqualTo("Septoriose");
        assertThat(diagnostic.getScore()).isEqualTo(0.8);
        assertThat(response.getAuteurAvisNom()).isEqualTo("Agronome");
        assertThat(response.getAuteurAvisPrenom()).isEqualTo("Test");
    }

    @Test
    void lAgronomeCorrigeOuDeclareIncertainAvecDesRegles() throws IOException {
        DiagnosticResponse propose = creerAvecProposition("Septoriose", 0.8);
        DiagnosticResponse nonCouvert = creerAvecProposition(null, null);
        Utilisateur agronome = creerAgronome();
        affecter(agronome);
        connecterComme(agronome, Role.AGRONOME);

        verifierRefusAvis(propose.getId(), avis(DecisionAvisDiagnostic.CORRIGE, " ", "Commentaire", null),
                HttpStatus.BAD_REQUEST);
        verifierRefusAvis(propose.getId(), avis(DecisionAvisDiagnostic.CORRIGE, "septoriose", "Commentaire", null),
                HttpStatus.BAD_REQUEST);
        verifierRefusAvis(nonCouvert.getId(), avis(DecisionAvisDiagnostic.CONFIRME, null, "Commentaire", null),
                HttpStatus.BAD_REQUEST);

        DiagnosticResponse corrige = diagnosticService.donnerAvis(propose.getId(),
                avis(DecisionAvisDiagnostic.CORRIGE, " Alternariose ", "Anneaux concentriques.", "Traiter au cuivre."));
        assertThat(corrige.getCategorieRetenue()).isEqualTo("Alternariose");
        assertThat(corrige.getCategoriePredite()).isEqualTo("Septoriose");
        assertThat(corrige.getRecommandation()).isEqualTo("Traiter au cuivre.");

        DiagnosticResponse incertain = diagnosticService.donnerAvis(nonCouvert.getId(),
                avis(DecisionAvisDiagnostic.INCERTAIN, "Ignorée", "Photo floue.", "Renvoyer une photo nette."));
        assertThat(incertain.getDecisionAvis()).isEqualTo(DecisionAvisDiagnostic.INCERTAIN);
        assertThat(incertain.getCategorieRetenue()).isNull();

        verifierRefusAvis(propose.getId(), avis(DecisionAvisDiagnostic.INCERTAIN, null, "Second avis", null),
                HttpStatus.CONFLICT);
    }

    @Test
    void refuseLAvisDUnAgriculteurOuDUnAgronomeNonAffecte() throws IOException {
        DiagnosticResponse cree = creerAvecProposition("Septoriose", 0.8);
        AvisDiagnosticRequest avis = avis(DecisionAvisDiagnostic.CONFIRME, null, "Commentaire", null);
        verifierRefusAvis(cree.getId(), avis, HttpStatus.FORBIDDEN);

        Utilisateur agronome = creerAgronome();
        connecterComme(agronome, Role.AGRONOME);
        verifierRefusAvis(cree.getId(), avis, HttpStatus.FORBIDDEN);
        verifierRefusAvis(Long.MAX_VALUE, avis, HttpStatus.NOT_FOUND);
        assertThat(diagnostics.findById(cree.getId()).orElseThrow().getDecisionAvis()).isNull();
    }

    @Test
    void enregistreLAvisParLApiEtLeRefuseApresRetraitDeLAffectation() throws Exception {
        DiagnosticResponse cree = creerAvecProposition("Septoriose", 0.8);
        Utilisateur agronome = creerAgronome();
        Affectation affectation = affecter(agronome);
        simulerCompte(agronome, Role.AGRONOME);
        String route = "/api/diagnostics/" + cree.getId() + "/avis";
        String autorisation = "Bearer " + agronome.getKeycloakId();
        String confirmation = "{\"decision\":\"CONFIRME\",\"commentaire\":\"ok\"}";

        api.perform(put(route).contentType("application/json").content(confirmation))
                .andExpect(status().isUnauthorized());
        api.perform(put(route).header("Authorization", autorisation).contentType("application/json")
                        .content("{\"decision\":\"CONFIRME\",\"commentaire\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.commentaire").exists());
        api.perform(put(route).header("Authorization", autorisation).contentType("application/json")
                        .content("{\"decision\":\"INCONNUE\",\"commentaire\":\"ok\"}"))
                .andExpect(status().isBadRequest());

        entityManager.remove(affectation);
        entityManager.flush();
        api.perform(put(route).header("Authorization", autorisation).contentType("application/json")
                        .content(confirmation))
                .andExpect(status().isForbidden());

        affecter(agronome);
        entityManager.flush();
        api.perform(put(route).header("Authorization", autorisation).contentType("application/json")
                        .content("{\"decision\":\"CORRIGE\",\"categorie\":\"Alternariose\","
                                + "\"commentaire\":\"Anneaux\",\"recommandation\":\"Traiter\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.decisionAvis").value("CORRIGE"))
                .andExpect(jsonPath("$.categorieRetenue").value("Alternariose"))
                .andExpect(jsonPath("$.categoriePredite").value("Septoriose"))
                .andExpect(jsonPath("$.auteurAvisNom").value("Agronome"))
                .andExpect(jsonPath("$.dateAvis").exists());
        api.perform(get("/api/diagnostics/" + cree.getId()).header("Authorization", autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommandation").value("Traiter"));
    }

    private DiagnosticResponse creerAvecProposition(String categorie, Double score) throws IOException {
        connecter(Role.AGRICULTEUR);
        if (!affectationExiste(auteur)) {
            affecter(auteur);
        }
        StatutAnalyseDiagnostic statut = categorie == null
                ? StatutAnalyseDiagnostic.CULTURE_NON_COUVERTE : StatutAnalyseDiagnostic.A_EXAMINER;
        when(clientMl.analyser(anyString(), anyString(), any()))
                .thenReturn(new DiagnosticMlResponse(statut, categorie, score, "v1"));
        return diagnosticService.creer(demande, photo("jpeg"));
    }

    private boolean affectationExiste(Utilisateur utilisateur) {
        return !entityManager.createQuery(
                        "select a.id from Affectation a where a.utilisateur = :u and a.parcelle = :p", Long.class)
                .setParameter("u", utilisateur).setParameter("p", parcelle).getResultList().isEmpty();
    }

    private Utilisateur creerAgronome() {
        long numero = System.nanoTime();
        Utilisateur agronome = Utilisateur.builder().keycloakId("avis-agronome-" + numero)
                .nom("Agronome").prenom("Test").email("avis-" + numero + "@example.test").build();
        entityManager.persist(agronome);
        return agronome;
    }

    private AvisDiagnosticRequest avis(DecisionAvisDiagnostic decision, String categorie, String commentaire,
            String recommandation) {
        AvisDiagnosticRequest request = new AvisDiagnosticRequest();
        request.setDecision(decision);
        request.setCategorie(categorie);
        request.setCommentaire(commentaire);
        request.setRecommandation(recommandation);
        return request;
    }

    private void verifierRefusAvis(Long id, AvisDiagnosticRequest request, HttpStatus statut) {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> diagnosticService.donnerAvis(id, request))
                .satisfies(exception -> assertThat(exception.getStatusCode()).isEqualTo(statut));
    }

    private void connecterComme(Utilisateur utilisateur, Role role) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("roleConnecte", role);
        request.setAttribute("utilisateurConnecte",
                new JWTClaimsSet.Builder().subject(utilisateur.getKeycloakId()).build());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private MockMultipartFile photo(String format) throws IOException {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, format, sortie);
        return new MockMultipartFile("photo", "feuille." + format, "image/" + format, sortie.toByteArray());
    }

    private void simulerCompte(Utilisateur utilisateur, Role role) throws Exception {
        String keycloakId = utilisateur.getKeycloakId();
        when(tokens.verifier(keycloakId)).thenReturn(new JWTClaimsSet.Builder().subject(keycloakId).build());
        UserRepresentation compte = new UserRepresentation();
        compte.setEnabled(true);
        when(comptes.consulter(keycloakId)).thenReturn(compte);
        when(comptes.consulterRole(keycloakId)).thenReturn(role);
    }

    private void connecter(Role role) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("roleConnecte", role);
        request.setAttribute("utilisateurConnecte", new JWTClaimsSet.Builder().subject(auteur.getKeycloakId()).build());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void nettoyerRequeteSimulee() {
        RequestContextHolder.resetRequestAttributes();
    }

    private Affectation affecter(Utilisateur utilisateur) {
        Affectation affectation = Affectation.builder().parcelle(parcelle).utilisateur(utilisateur).build();
        entityManager.persist(affectation);
        return affectation;
    }

    private void verifierRefus(HttpStatus statut) {
        long avant = diagnostics.count();
        verifierRejetPhoto(null, statut);
        assertThat(diagnostics.count()).isEqualTo(avant);
    }

    private void verifierRejetPhoto(MockMultipartFile photo, HttpStatus statut) {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> diagnosticService.creer(demande, photo))
                .satisfies(exception -> assertThat(exception.getStatusCode()).isEqualTo(statut));
    }
}

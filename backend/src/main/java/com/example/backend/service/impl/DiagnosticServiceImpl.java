package com.example.backend.service.impl;

import com.example.backend.dto.diagnostic.AvisDiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticMlResponse;
import com.example.backend.dto.diagnostic.DiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticResponse;
import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import com.example.backend.dto.pagination.PageResponse;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import com.example.backend.repository.DiagnosticRepository;
import com.example.backend.repository.PlantationRepository;
import com.example.backend.repository.UtilisateurRepository;
import com.example.backend.service.AutorisationService;
import com.example.backend.service.DiagnosticMlClient;
import com.example.backend.service.DiagnosticService;
import com.example.backend.service.NotificationEmailService;
import com.example.backend.service.NotificationService;
import com.example.backend.storage.StockagePhotoDiagnostic;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class DiagnosticServiceImpl implements DiagnosticService {
    private final DiagnosticRepository diagnosticRepository;
    private final PlantationRepository plantationRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AutorisationService autorisationService;
    private final StockagePhotoDiagnostic stockage;
    private final DiagnosticMlClient clientMl;
    private final TransactionTemplate transaction;
    private final NotificationEmailService notificationEmail;
    private final NotificationService notification;

    @Override
    public DiagnosticResponse creer(DiagnosticRequest request, MultipartFile photo) {
        DemandeEnregistree demande = transaction.execute(statut -> enregistrer(request, photo));
        DiagnosticMlResponse analyse = analyser(demande);
        return transaction.execute(statut -> {
            Diagnostic diagnostic = rechercherDiagnostic(demande.id());
            diagnostic.enregistrerAnalyse(analyse.getStatut(), analyse.getCategorie(),
                    analyse.getScore(), analyse.getVersionModele());
            notification.diagnosticAExaminer(diagnostic);
            return convertirEnResponse(diagnostic);
        });
    }

    private DemandeEnregistree enregistrer(DiagnosticRequest request, MultipartFile photo) {
        autorisationService.verifierAgriculteur();
        Long plantationId = request.getPlantationId();
        if (plantationId == null || plantationId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identifiant de plantation invalide");
        }
        Plantation plantation = rechercherPlantation(plantationId);
        autorisationService.verifierAccesParcelle(plantation.getParcelle().getId());
        Utilisateur auteur = utilisateurRepository.findByKeycloakId(autorisationService.obtenirKeycloakId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Profil métier introuvable"));

        String nomPhoto = stockage.enregistrer(photo);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int statut) {
                if (statut == STATUS_ROLLED_BACK) {
                    stockage.supprimer(nomPhoto);
                }
            }
        });
        Diagnostic diagnostic = Diagnostic.builder()
                .plantation(plantation)
                .auteur(auteur)
                .dateDemande(Instant.now())
                .nomPhoto(nomPhoto)
                .build();
        Diagnostic enregistre = diagnosticRepository.save(diagnostic);
        return new DemandeEnregistree(enregistre.getId(), nomPhoto, plantation.getVariete().getCulture().getNom());
    }

    private DiagnosticMlResponse analyser(DemandeEnregistree demande) {
        PhotoDiagnosticResponse photo;
        try {
            photo = stockage.lire(demande.nomPhoto());
        } catch (ResponseStatusException exception) {
            return new DiagnosticMlResponse(StatutAnalyseDiagnostic.MODELE_INDISPONIBLE, null, null, null);
        }
        return clientMl.analyser(demande.culture(), demande.nomPhoto(), photo);
    }

    @Override
    @Transactional(readOnly = true)
    public PhotoDiagnosticResponse consulterPhoto(Long id) {
        Diagnostic diagnostic = rechercherDiagnosticAccessible(id);
        return stockage.lire(diagnostic.getNomPhoto());
    }

    @Override
    @Transactional(readOnly = true)
    public DiagnosticResponse consulterParId(Long id) {
        return convertirEnResponse(rechercherDiagnosticAccessible(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DiagnosticResponse> consulterPage(Long plantationId, Pageable pagination) {
        Plantation plantation = rechercherPlantation(plantationId);
        autorisationService.verifierAccesParcelle(plantation.getParcelle().getId());
        Page<DiagnosticResponse> page = diagnosticRepository.findByPlantation_Id(plantationId, pagination)
                .map(this::convertirEnResponse);
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional
    public DiagnosticResponse donnerAvis(Long id, AvisDiagnosticRequest request) {
        autorisationService.verifierAgronome();
        Diagnostic diagnostic = rechercherDiagnosticAccessible(id);
        if (diagnostic.getDecisionAvis() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un avis a déjà été donné pour ce diagnostic");
        }
        Utilisateur agronome = utilisateurRepository.findByKeycloakId(autorisationService.obtenirKeycloakId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Profil métier introuvable"));

        String categorieRetenue = categorieRetenue(diagnostic, request);
        String recommandation = request.getRecommandation() == null || request.getRecommandation().isBlank()
                ? null : request.getRecommandation().trim();
        diagnostic.enregistrerAvis(request.getDecision(), categorieRetenue, request.getCommentaire().trim(),
                recommandation, agronome, Instant.now());
        notification.avisDiagnosticDonne(diagnostic);
        notificationEmail.avisDiagnosticDonne(diagnostic);
        return convertirEnResponse(diagnostic);
    }

    // Confirmer reprend la proposition du modèle, corriger impose une autre catégorie,
    // et un avis incertain ne retient aucune catégorie.
    private String categorieRetenue(Diagnostic diagnostic, AvisDiagnosticRequest request) {
        String proposition = diagnostic.getCategoriePredite();
        if (request.getDecision() == DecisionAvisDiagnostic.CONFIRME) {
            if (proposition == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Aucune proposition du modèle à confirmer : corrigez ou déclarez le résultat incertain");
            }
            return proposition;
        }
        if (request.getDecision() == DecisionAvisDiagnostic.CORRIGE) {
            String categorie = request.getCategorie() == null ? "" : request.getCategorie().trim();
            if (categorie.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Indiquez la catégorie corrigée");
            }
            if (categorie.equalsIgnoreCase(proposition)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La catégorie est identique à la proposition : choisissez « Confirmer »");
            }
            return categorie;
        }
        return null;
    }

    private Plantation rechercherPlantation(Long id) {
        return plantationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plantation introuvable"));
    }

    private Diagnostic rechercherDiagnosticAccessible(Long id) {
        Diagnostic diagnostic = rechercherDiagnostic(id);
        autorisationService.verifierAccesParcelle(diagnostic.getPlantation().getParcelle().getId());
        return diagnostic;
    }

    private Diagnostic rechercherDiagnostic(Long id) {
        return diagnosticRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Diagnostic introuvable"));
    }

    private DiagnosticResponse convertirEnResponse(Diagnostic diagnostic) {
        DiagnosticResponse response = new DiagnosticResponse();
        response.setId(diagnostic.getId());
        response.setPlantationId(diagnostic.getPlantation().getId());
        response.setDateDemande(diagnostic.getDateDemande());
        response.setAuteurNom(diagnostic.getAuteur().getNom());
        response.setAuteurPrenom(diagnostic.getAuteur().getPrenom());
        response.setStatutAnalyse(diagnostic.getStatutAnalyse() == null
                ? StatutAnalyseDiagnostic.EN_ATTENTE : diagnostic.getStatutAnalyse());
        response.setCategoriePredite(diagnostic.getCategoriePredite());
        response.setScore(diagnostic.getScore());
        response.setVersionModele(diagnostic.getVersionModele());
        response.setDecisionAvis(diagnostic.getDecisionAvis());
        response.setCategorieRetenue(diagnostic.getCategorieRetenue());
        response.setCommentaireAvis(diagnostic.getCommentaireAvis());
        response.setRecommandation(diagnostic.getRecommandation());
        response.setDateAvis(diagnostic.getDateAvis());
        if (diagnostic.getAuteurAvis() != null) {
            response.setAuteurAvisNom(diagnostic.getAuteurAvis().getNom());
            response.setAuteurAvisPrenom(diagnostic.getAuteurAvis().getPrenom());
        }
        return response;
    }

    private record DemandeEnregistree(Long id, String nomPhoto, String culture) {
    }
}

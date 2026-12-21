package com.example.backend.service.impl;

import com.example.backend.dto.notification.CompteurNotificationsResponse;
import com.example.backend.dto.notification.NotificationResponse;
import com.example.backend.dto.pagination.PageResponse;
import com.example.backend.entity.Affectation;
import com.example.backend.entity.Alerte;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Notification;
import com.example.backend.entity.Parcelle;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.enums.Role;
import com.example.backend.enums.TypeAlerte;
import com.example.backend.enums.TypeNotification;
import com.example.backend.repository.AffectationRepository;
import com.example.backend.repository.NotificationRepository;
import com.example.backend.service.AutorisationService;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {
    // Comme dans l'application, les dates des prévisions sont affichées en UTC.
    private static final DateTimeFormatter FORMAT_PREVISION =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final NotificationRepository notificationRepository;
    private final AffectationRepository affectationRepository;
    private final AutorisationService autorisationService;
    private final CompteKeycloakService compteKeycloakService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> consulterPage(Pageable pagination) {
        Page<NotificationResponse> page = notificationRepository
                .findByKeycloakIdOrderByDateCreationDescIdDesc(autorisationService.obtenirKeycloakId(), pagination)
                .map(this::convertirEnResponse);
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public CompteurNotificationsResponse consulterCompteur() {
        return new CompteurNotificationsResponse(
                notificationRepository.countByKeycloakIdAndDateLectureIsNull(autorisationService.obtenirKeycloakId()));
    }

    @Override
    @Transactional
    public void marquerLue(Long id) {
        // Une notification d'un autre compte est traitée comme inexistante.
        Notification notification = notificationRepository.findByIdAndKeycloakId(id, autorisationService.obtenirKeycloakId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        if (notification.getDateLecture() == null) {
            notification.setDateLecture(Instant.now());
        }
    }

    @Override
    @Transactional
    public void marquerToutesLues() {
        notificationRepository.marquerToutesLues(autorisationService.obtenirKeycloakId(), Instant.now());
    }

    @Override
    @Transactional
    public void diagnosticAExaminer(Diagnostic diagnostic) {
        Plantation plantation = diagnostic.getPlantation();
        Set<String> agronomes = new LinkedHashSet<>();
        for (Affectation affectation : affectationRepository.findByParcelle_IdOrderByIdDesc(plantation.getParcelle().getId())) {
            String keycloakId = affectation.getUtilisateur().getKeycloakId();
            if (estAgronome(keycloakId)) agronomes.add(keycloakId);
        }
        Utilisateur auteur = diagnostic.getAuteur();
        String message = auteur.getPrenom() + " " + auteur.getNom() + " a envoyé une photo pour la plantation « "
                + nomPlantation(plantation) + " » de la parcelle « " + plantation.getParcelle().getNom() + " ».";
        agronomes.forEach(keycloakId -> creer(keycloakId, TypeNotification.DIAGNOSTIC_A_EXAMINER,
                "Diagnostic à examiner", message, lienDiagnostic(diagnostic)));
    }

    @Override
    @Transactional
    public void avisDiagnosticDonne(Diagnostic diagnostic) {
        Utilisateur agronome = diagnostic.getAuteurAvis();
        String decision = switch (diagnostic.getDecisionAvis()) {
            case CONFIRME -> "proposition confirmée";
            case CORRIGE -> "résultat corrigé";
            case INCERTAIN -> "résultat incertain";
        };
        String retenu = diagnostic.getCategorieRetenue() == null ? "" : " (" + diagnostic.getCategorieRetenue() + ")";
        creer(diagnostic.getAuteur().getKeycloakId(), TypeNotification.AVIS_DIAGNOSTIC, "Avis reçu sur votre diagnostic",
                agronome.getPrenom() + " " + agronome.getNom() + " : " + decision + retenu + ", plantation « "
                        + nomPlantation(diagnostic.getPlantation()) + " ».",
                lienDiagnostic(diagnostic));
        // Le diagnostic n'attend plus d'avis : la notification disparaît des non lues de tous les agronomes.
        notificationRepository.marquerLuesPourTous(TypeNotification.DIAGNOSTIC_A_EXAMINER,
                lienDiagnostic(diagnostic), Instant.now());
    }

    @Override
    @Transactional
    public void alertesCritiques(Parcelle parcelle, List<Alerte> alertes) {
        if (alertes.isEmpty()) return;
        Set<String> destinataires = new LinkedHashSet<>();
        for (Affectation affectation : affectationRepository.findByParcelle_IdOrderByIdDesc(parcelle.getId())) {
            destinataires.add(affectation.getUtilisateur().getKeycloakId());
        }
        if (destinataires.isEmpty()) return;

        List<Alerte> triees = alertes.stream().sorted(Comparator.comparing(Alerte::getDatePrevision)).toList();
        Set<String> types = new LinkedHashSet<>();
        triees.forEach(alerte -> types.add(libelle(alerte.getType())));
        String message = "Parcelle « " + parcelle.getNom() + " » : " + String.join(", ", types)
                + (triees.size() > 1 ? " (" + triees.size() + " échéances)" : "")
                + ", à partir du " + FORMAT_PREVISION.format(triees.getFirst().getDatePrevision()) + ".";
        String lien = triees.size() == 1 ? "/alertes/" + triees.getFirst().getId() : "/alertes";
        destinataires.forEach(keycloakId ->
                creer(keycloakId, TypeNotification.ALERTE_CRITIQUE, "Alerte météo critique", message, lien));
    }

    private boolean estAgronome(String keycloakId) {
        try {
            return compteKeycloakService.consulterRole(keycloakId) == Role.AGRONOME;
        } catch (RuntimeException exception) {
            // Sans réponse de Keycloak, ce compte ne reçoit pas la notification : la photo reste enregistrée.
            log.warn("Rôle introuvable pour une notification de diagnostic ({})", exception.getClass().getSimpleName());
            return false;
        }
    }

    private void creer(String keycloakId, TypeNotification type, String titre, String message, String lien) {
        notificationRepository.save(Notification.builder()
                .keycloakId(keycloakId)
                .type(type)
                .titre(titre)
                .message(tronquer(message, 500))
                .lien(lien)
                .dateCreation(Instant.now())
                .build());
    }

    private NotificationResponse convertirEnResponse(Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setType(notification.getType());
        response.setTitre(notification.getTitre());
        response.setMessage(notification.getMessage());
        response.setLien(notification.getLien());
        response.setDateCreation(notification.getDateCreation());
        response.setDateLecture(notification.getDateLecture());
        return response;
    }

    private static String lienDiagnostic(Diagnostic diagnostic) {
        return "/diagnostics/" + diagnostic.getId();
    }

    private static String nomPlantation(Plantation plantation) {
        return plantation.getVariete().getCulture().getNom() + " " + plantation.getVariete().getNom();
    }

    private static String libelle(TypeAlerte type) {
        return switch (type) {
            case CHALEUR -> "chaleur";
            case GEL -> "gel";
            case PLUIE_IMPORTANTE -> "pluie importante";
        };
    }

    private static String tronquer(String texte, int longueur) {
        return texte.length() <= longueur ? texte : texte.substring(0, longueur - 1) + "…";
    }
}

package com.example.backend.service;

import com.example.backend.dto.notification.CompteurNotificationsResponse;
import com.example.backend.dto.notification.NotificationResponse;
import com.example.backend.dto.pagination.PageResponse;
import com.example.backend.entity.Alerte;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Parcelle;
import org.springframework.data.domain.Pageable;
import java.util.List;

/** Notifications dans l'application, propres à chaque compte connecté. */
public interface NotificationService {

    PageResponse<NotificationResponse> consulterPage(Pageable pagination);

    CompteurNotificationsResponse consulterCompteur();

    void marquerLue(Long id);

    void marquerToutesLues();

    /** Prévient les agronomes affectés à la parcelle qu'une photo attend leur avis. */
    void diagnosticAExaminer(Diagnostic diagnostic);

    /** Prévient l'auteur de l'avis reçu ; les autres agronomes n'ont plus à examiner ce diagnostic. */
    void avisDiagnosticDonne(Diagnostic diagnostic);

    /** Prévient les personnes affectées à la parcelle des nouvelles alertes critiques, en une notification. */
    void alertesCritiques(Parcelle parcelle, List<Alerte> alertes);
}

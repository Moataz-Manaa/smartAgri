package com.example.backend.service;

import com.example.backend.entity.Alerte;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Parcelle;

import java.util.List;

/**
 * E-mails métier. Ils partent après la validation de la transaction en cours, seulement vers
 * des comptes actifs ; un échec d'envoi est journalisé sans annuler l'action métier.
 */
public interface NotificationEmailService {

    /** Prévient l'auteur du diagnostic que l'agronome a donné son avis. */
    void avisDiagnosticDonne(Diagnostic diagnostic);

    /** Prévient les personnes affectées à la parcelle de nouvelles alertes critiques, en un seul e-mail. */
    void alertesCritiques(Parcelle parcelle, List<Alerte> alertes);
}

package com.example.backend.entity;

import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "diagnostics")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Diagnostic {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plantation_id", nullable = false, updatable = false)
    private Plantation plantation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Utilisateur auteur;

    @Column(nullable = false, updatable = false)
    private Instant dateDemande;

    @Column(name = "nom_photo", updatable = false)
    private String nomPhoto;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    @Builder.Default
    private StatutAnalyseDiagnostic statutAnalyse = StatutAnalyseDiagnostic.EN_ATTENTE;

    private String categoriePredite;
    private Double score;

    @Column(length = 100)
    private String versionModele;

    // Avis de l'agronome : la prédiction initiale ci-dessus n'est jamais modifiée.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private DecisionAvisDiagnostic decisionAvis;

    private String categorieRetenue;

    @Column(length = 2000)
    private String commentaireAvis;

    @Column(length = 2000)
    private String recommandation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auteur_avis_id")
    private Utilisateur auteurAvis;

    private Instant dateAvis;

    public void enregistrerAvis(DecisionAvisDiagnostic decision, String categorieRetenue, String commentaire,
            String recommandation, Utilisateur auteur, Instant date) {
        this.decisionAvis = decision;
        this.categorieRetenue = categorieRetenue;
        this.commentaireAvis = commentaire;
        this.recommandation = recommandation;
        this.auteurAvis = auteur;
        this.dateAvis = date;
    }

    public void enregistrerAnalyse(StatutAnalyseDiagnostic statut, String categorie, Double score, String versionModele) {
        this.statutAnalyse = statut;
        this.categoriePredite = categorie;
        this.score = score;
        this.versionModele = versionModele;
    }
}

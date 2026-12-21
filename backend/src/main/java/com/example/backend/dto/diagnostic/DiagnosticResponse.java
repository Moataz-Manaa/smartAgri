package com.example.backend.dto.diagnostic;

import com.example.backend.enums.DecisionAvisDiagnostic;
import com.example.backend.enums.StatutAnalyseDiagnostic;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class DiagnosticResponse {
    private Long id;
    private Long plantationId;
    private Instant dateDemande;
    private String auteurNom;
    private String auteurPrenom;
    private StatutAnalyseDiagnostic statutAnalyse;
    private String categoriePredite;
    private Double score;
    private String versionModele;
    private DecisionAvisDiagnostic decisionAvis;
    private String categorieRetenue;
    private String commentaireAvis;
    private String recommandation;
    private String auteurAvisNom;
    private String auteurAvisPrenom;
    private Instant dateAvis;
}

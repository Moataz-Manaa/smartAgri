package com.example.backend.dto.diagnostic;

import com.example.backend.enums.StatutAnalyseDiagnostic;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DiagnosticMlResponse {
    private StatutAnalyseDiagnostic statut;
    private String categorie;
    private Double score;

    @JsonProperty("version_modele")
    private String versionModele;
}

package com.example.backend.dto.diagnostic;

import com.example.backend.enums.DecisionAvisDiagnostic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AvisDiagnosticRequest {
    @NotNull
    private DecisionAvisDiagnostic decision;

    // Obligatoire uniquement pour une correction : le service vérifie cette règle.
    @Size(max = 255)
    private String categorie;

    @NotBlank
    @Size(max = 2000)
    private String commentaire;

    @Size(max = 2000)
    private String recommandation;
}

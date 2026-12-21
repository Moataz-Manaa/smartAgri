package com.example.backend.dto.diagnostic;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DiagnosticRequest {
    @NotNull
    @Positive
    private Long plantationId;
}

package com.example.backend.dto.diagnostic;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.MediaType;

@Getter
@AllArgsConstructor
public class PhotoDiagnosticResponse {
    private final MediaType type;
    private final byte[] contenu;
}

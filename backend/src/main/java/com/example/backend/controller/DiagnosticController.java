package com.example.backend.controller;

import com.example.backend.dto.diagnostic.AvisDiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticResponse;
import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import com.example.backend.dto.pagination.PageResponse;
import com.example.backend.dto.pagination.PaginationRequest;
import com.example.backend.service.DiagnosticService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;

@RestController
@RequestMapping("/api/diagnostics")
@RequiredArgsConstructor
public class DiagnosticController {
    private final DiagnosticService diagnosticService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DiagnosticResponse> creer(@Valid @ModelAttribute DiagnosticRequest request,
            @RequestParam(value = "photo", required = false) MultipartFile photo) {
        DiagnosticResponse diagnostic = diagnosticService.creer(request, photo);
        return ResponseEntity.created(URI.create("/api/diagnostics/" + diagnostic.getId()))
                .cacheControl(CacheControl.noStore())
                .body(diagnostic);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DiagnosticResponse> consulterParId(@PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(diagnosticService.consulterParId(id));
    }

    @GetMapping("/pagination")
    public ResponseEntity<PageResponse<DiagnosticResponse>> consulterPage(@RequestParam Long plantationId,
            @Valid @ModelAttribute PaginationRequest pagination) {
        PageRequest page = PageRequest.of(pagination.getPage(), pagination.getTaille(),
                Sort.by(Sort.Direction.DESC, "dateDemande", "id"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(diagnosticService.consulterPage(plantationId, page));
    }

    @PutMapping("/{id}/avis")
    public ResponseEntity<DiagnosticResponse> donnerAvis(@PathVariable Long id,
            @Valid @RequestBody AvisDiagnosticRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(diagnosticService.donnerAvis(id, request));
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> consulterPhoto(@PathVariable Long id) {
        PhotoDiagnosticResponse photo = diagnosticService.consulterPhoto(id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(photo.getType())
                .body(photo.getContenu());
    }
}

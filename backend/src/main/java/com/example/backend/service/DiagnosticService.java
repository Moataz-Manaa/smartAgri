package com.example.backend.service;

import com.example.backend.dto.diagnostic.AvisDiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticRequest;
import com.example.backend.dto.diagnostic.DiagnosticResponse;
import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import com.example.backend.dto.pagination.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface DiagnosticService {
    DiagnosticResponse creer(DiagnosticRequest request, MultipartFile photo);
    DiagnosticResponse consulterParId(Long id);
    PageResponse<DiagnosticResponse> consulterPage(Long plantationId, Pageable pagination);
    PhotoDiagnosticResponse consulterPhoto(Long id);
    DiagnosticResponse donnerAvis(Long id, AvisDiagnosticRequest request);
}

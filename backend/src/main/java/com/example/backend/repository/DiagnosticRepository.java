package com.example.backend.repository;

import com.example.backend.entity.Diagnostic;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiagnosticRepository extends JpaRepository<Diagnostic, Long> {
    @EntityGraph(attributePaths = "auteur")
    Page<Diagnostic> findByPlantation_Id(Long plantationId, Pageable pagination);
}

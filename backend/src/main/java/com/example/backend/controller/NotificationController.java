package com.example.backend.controller;

import com.example.backend.dto.notification.CompteurNotificationsResponse;
import com.example.backend.dto.notification.NotificationResponse;
import com.example.backend.dto.pagination.PageResponse;
import com.example.backend.dto.pagination.PaginationRequest;
import com.example.backend.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping("/pagination")
    public PageResponse<NotificationResponse> consulterPage(@Valid @ModelAttribute PaginationRequest pagination) {
        return notificationService.consulterPage(PageRequest.of(pagination.getPage(), pagination.getTaille()));
    }

    @GetMapping("/compteur")
    public CompteurNotificationsResponse consulterCompteur() {
        return notificationService.consulterCompteur();
    }

    @PutMapping("/{id}/lecture")
    public ResponseEntity<Void> marquerLue(@PathVariable("id") Long id) {
        notificationService.marquerLue(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/lecture")
    public ResponseEntity<Void> marquerToutesLues() {
        notificationService.marquerToutesLues();
        return ResponseEntity.noContent().build();
    }
}

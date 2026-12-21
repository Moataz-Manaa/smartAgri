package com.example.backend.entity;

import com.example.backend.enums.TypeNotification;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notification_compte_lecture",
        columnList = "keycloak_id,date_lecture"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Compte destinataire, tel qu'il figure dans le token.
    @Column(name = "keycloak_id", nullable = false, updatable = false)
    private String keycloakId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private TypeNotification type;

    @Column(nullable = false, length = 200, updatable = false)
    private String titre;

    @Column(nullable = false, length = 500, updatable = false)
    private String message;

    // Chemin de la page à ouvrir dans l'application, par exemple /diagnostics/7.
    @Column(nullable = false, length = 200, updatable = false)
    private String lien;

    @Column(nullable = false, updatable = false)
    private Instant dateCreation;

    @Column(name = "date_lecture")
    private Instant dateLecture;
}

package com.example.backend.dto.notification;

import com.example.backend.enums.TypeNotification;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Getter
@Setter
public class NotificationResponse {
    private Long id;
    private TypeNotification type;
    private String titre;
    private String message;
    private String lien;
    private Instant dateCreation;
    private Instant dateLecture;
}

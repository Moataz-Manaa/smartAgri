package com.example.backend.repository;

import com.example.backend.entity.Notification;
import com.example.backend.enums.TypeNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByKeycloakIdOrderByDateCreationDescIdDesc(String keycloakId, Pageable pagination);

    long countByKeycloakIdAndDateLectureIsNull(String keycloakId);

    Optional<Notification> findByIdAndKeycloakId(Long id, String keycloakId);

    @Modifying
    @Query("update Notification n set n.dateLecture = :date where n.keycloakId = :keycloakId and n.dateLecture is null")
    int marquerToutesLues(@Param("keycloakId") String keycloakId, @Param("date") Instant date);

    @Modifying
    @Query("update Notification n set n.dateLecture = :date where n.type = :type and n.lien = :lien and n.dateLecture is null")
    int marquerLuesPourTous(@Param("type") TypeNotification type, @Param("lien") String lien, @Param("date") Instant date);
}

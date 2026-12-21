package com.example.backend.dto.utilisateur;

import com.example.backend.enums.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UtilisateurResponse {

    private Long id;

    private String keycloakId;

    private String username;

    private String nom;

    private String prenom;

    private String email;

    private Role role;

    private boolean actif;

    /**
     * Renseigné uniquement à la création : false si le compte existe
     * mais que l'e-mail d'invitation n'a pas pu partir.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean invitationEnvoyee;
}
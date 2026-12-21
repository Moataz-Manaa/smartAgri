export type RoleUtilisateur = 'ADMIN' | 'AGRICULTEUR' | 'AGRONOME';

export interface UtilisateurModificationRequest {
  nom: string;
  prenom: string;
  email: string;
  role: RoleUtilisateur;
}

/** Pas de mot de passe : l'utilisateur le choisit depuis l'e-mail d'invitation. */
export interface UtilisateurCreationRequest extends UtilisateurModificationRequest {
  username: string;
}

export interface UtilisateurResponse {
  id: number;
  keycloakId: string;
  username: string;
  nom: string;
  prenom: string;
  email: string;
  role: RoleUtilisateur | null;
  actif: boolean;
  /** Présent seulement à la création : false si l'e-mail d'invitation n'est pas parti. */
  invitationEnvoyee?: boolean;
}

/** Message affiché par la liste après la création d'un compte. */
export interface MessageCreation {
  succes: boolean;
  texte: string;
}

export type TypeNotification = 'AVIS_DIAGNOSTIC' | 'DIAGNOSTIC_A_EXAMINER' | 'ALERTE_CRITIQUE';

export interface NotificationResponse {
  id: number;
  type: TypeNotification;
  titre: string;
  message: string;
  /** Chemin de la page à ouvrir, par exemple /diagnostics/7. */
  lien: string;
  dateCreation: string;
  dateLecture: string | null;
}

export interface CompteurNotificationsResponse {
  nonLues: number;
}

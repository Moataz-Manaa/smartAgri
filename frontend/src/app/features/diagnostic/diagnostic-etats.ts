import { HttpErrorResponse } from '@angular/common/http';
import { DecisionAvisDiagnostic, StatutAnalyseDiagnostic } from '../../core/models/diagnostic';

export const ETATS_ANALYSE: Record<StatutAnalyseDiagnostic, { libelle: string; message: string }> =
  {
    EN_ATTENTE: {
      libelle: 'Analyse en attente',
      message: 'La demande a été enregistrée. L’analyse automatique est en attente.',
    },
    A_EXAMINER: {
      libelle: 'Proposition du modèle',
      message: '',
    },
    RESULTAT_INCERTAIN: {
      libelle: 'Résultat incertain',
      message: 'Le modèle signale une incertitude sur la catégorie à proposer.',
    },
    CULTURE_NON_COUVERTE: {
      libelle: 'Culture hors couverture',
      message: 'Cette culture est hors couverture du modèle.',
    },
    MODELE_INDISPONIBLE: {
      libelle: 'Analyse indisponible',
      message: 'Le service d’analyse était indisponible lors de la demande.',
    },
  };

export const DECISIONS_AVIS: Record<DecisionAvisDiagnostic, string> = {
  CONFIRME: 'Proposition confirmée',
  CORRIGE: 'Résultat corrigé',
  INCERTAIN: 'Résultat incertain',
};

// Suggestions pour la correction : l'agronome peut aussi saisir une autre catégorie.
export const CATEGORIES_SUGGEREES = [
  'Feuille saine',
  'Alternariose',
  'Septoriose',
  'Mildiou',
  'Oïdium',
  'Carence nutritive',
  'Ravageur',
];

export function messageErreurDiagnostic(erreur: unknown, introuvable: string): string {
  if (erreur instanceof HttpErrorResponse) {
    if (erreur.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
    if (erreur.status === 403) return 'Vous ne disposez plus des droits pour cette plantation.';
    if (erreur.status === 404) return introuvable;
  }
  return 'Impossible de consulter les diagnostics. Vérifiez votre connexion et votre session.';
}

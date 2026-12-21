import { TypeIcone } from '../components/icone-activite/icone-activite';

export interface ApparenceActivite {
  /** Nom court, utilisé sur les boutons et dans le journal. */
  libelle: string;
  /** Titre du panneau de saisie. */
  titreSaisie: string;
  /** Titre du panneau lorsqu'une activité existante est modifiée. */
  titreModification: string;
  /** Couleurs de la pastille d'icône (classes Tailwind). */
  pastille: string;
}

/** Libellés et couleurs communs à la barre d'actions et au journal. */
export const APPARENCE_ACTIVITES: Record<TypeIcone, ApparenceActivite> = {
  OBSERVATION: {
    libelle: 'Observation',
    titreSaisie: 'Ajouter une observation',
    titreModification: 'Modifier l’observation',
    pastille: 'bg-violet-50 text-violet-700',
  },
  IRRIGATION: {
    libelle: 'Irrigation',
    titreSaisie: 'Enregistrer une irrigation',
    titreModification: 'Modifier l’irrigation',
    pastille: 'bg-sky-50 text-sky-700',
  },
  FERTILISATION: {
    libelle: 'Fertilisation',
    titreSaisie: 'Enregistrer une fertilisation',
    titreModification: 'Modifier la fertilisation',
    pastille: 'bg-lime-50 text-lime-700',
  },
  TRAITEMENT: {
    libelle: 'Traitement',
    titreSaisie: 'Enregistrer un traitement',
    titreModification: 'Modifier le traitement',
    pastille: 'bg-amber-50 text-amber-700',
  },
  RECOLTE: {
    libelle: 'Récolte',
    titreSaisie: 'Enregistrer une récolte',
    titreModification: 'Modifier la récolte',
    pastille: 'bg-orange-50 text-orange-700',
  },
  PHOTO: {
    libelle: 'Photo',
    titreSaisie: 'Diagnostic par photo',
    titreModification: 'Diagnostic par photo',
    pastille: 'bg-emerald-50 text-emerald-700',
  },
};

export type StatutAnalyseDiagnostic =
  | 'EN_ATTENTE'
  | 'A_EXAMINER'
  | 'RESULTAT_INCERTAIN'
  | 'CULTURE_NON_COUVERTE'
  | 'MODELE_INDISPONIBLE';

export type DecisionAvisDiagnostic = 'CONFIRME' | 'CORRIGE' | 'INCERTAIN';

export interface DiagnosticResponse {
  id: number;
  plantationId: number;
  dateDemande: string;
  auteurNom: string;
  auteurPrenom: string;
  statutAnalyse: StatutAnalyseDiagnostic;
  categoriePredite: string | null;
  score: number | null;
  versionModele: string | null;
  decisionAvis: DecisionAvisDiagnostic | null;
  categorieRetenue: string | null;
  commentaireAvis: string | null;
  recommandation: string | null;
  auteurAvisNom: string | null;
  auteurAvisPrenom: string | null;
  dateAvis: string | null;
}

export interface AvisDiagnosticRequest {
  decision: DecisionAvisDiagnostic;
  categorie: string | null;
  commentaire: string;
  recommandation: string | null;
}

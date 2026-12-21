import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, inject, input, output, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Subscription } from 'rxjs';
import {
  AvisDiagnosticRequest,
  DecisionAvisDiagnostic,
  DiagnosticResponse,
} from '../../../core/models/diagnostic';
import { DiagnosticService } from '../../../core/services/diagnostic';
import { CATEGORIES_SUGGEREES } from '../diagnostic-etats';

// Formulaire de l'agronome affecté : confirmer, corriger ou déclarer le résultat incertain.
@Component({
  selector: 'app-diagnostic-avis',
  imports: [FormsModule],
  templateUrl: './diagnostic-avis.html',
})
export class DiagnosticAvis implements OnDestroy {
  private service = inject(DiagnosticService);
  private requete?: Subscription;

  diagnostic = input.required<DiagnosticResponse>();
  avisDonne = output<DiagnosticResponse>();

  categoriesSuggerees = CATEGORIES_SUGGEREES;
  decision: DecisionAvisDiagnostic | null = null;
  categorie = '';
  commentaire = '';
  recommandation = '';
  envoi = signal(false);
  erreur = signal('');

  envoyer(formulaire: NgForm): void {
    if (this.envoi()) return;
    this.erreur.set('');
    const decision = this.decision;
    const categorie = this.categorie.trim();
    if (
      formulaire.invalid ||
      decision === null ||
      this.commentaire.trim() === '' ||
      (decision === 'CONFIRME' && !this.diagnostic().categoriePredite) ||
      (decision === 'CORRIGE' && categorie === '')
    ) {
      formulaire.control.markAllAsTouched();
      this.erreur.set('Choisissez une décision et complétez les champs obligatoires.');
      return;
    }

    const avis: AvisDiagnosticRequest = {
      decision,
      categorie: decision === 'CORRIGE' ? categorie : null,
      commentaire: this.commentaire.trim(),
      recommandation: this.recommandation.trim() || null,
    };
    this.envoi.set(true);
    this.requete = this.service.donnerAvis(this.diagnostic().id, avis).subscribe({
      next: (resultat) => {
        this.envoi.set(false);
        this.avisDonne.emit(resultat);
      },
      error: (erreur: unknown) => {
        this.envoi.set(false);
        this.erreur.set(this.messageErreur(erreur));
      },
    });
  }

  private messageErreur(erreur: unknown): string {
    if (erreur instanceof HttpErrorResponse) {
      if (erreur.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
      if (erreur.status === 403)
        return 'Vous n’êtes pas affecté à la parcelle de cette plantation.';
      if (erreur.status === 409)
        return 'Un avis a déjà été donné pour ce diagnostic. Actualisez la page.';
      if (erreur.status === 400 && typeof erreur.error?.message === 'string')
        return erreur.error.message;
    }
    return 'Impossible d’enregistrer l’avis. Vérifiez votre connexion et réessayez.';
  }

  ngOnDestroy(): void {
    this.requete?.unsubscribe();
  }
}

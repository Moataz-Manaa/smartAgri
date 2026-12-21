import {
  Component,
  EventEmitter,
  Input,
  OnChanges,
  OnDestroy,
  Output,
  inject,
  signal,
} from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription } from 'rxjs';
import { FertilisationResponse } from '../../../core/models/fertilisation';
import { FertilisationService } from '../../../core/services/fertilisation';
import { AuthService } from '../../../core/services/auth';
import { UniteQuantitePipe } from '../../../shared/pipes/unite-quantite';
import { Pagination } from '../../../shared/components/pagination/pagination';
import { IconeActivite } from '../../../shared/components/icone-activite/icone-activite';
import { IconeModifier } from '../../../shared/components/icone-modifier/icone-modifier';

@Component({
  selector: 'app-fertilisation-liste',
  imports: [DatePipe, DecimalPipe, Pagination, UniteQuantitePipe, IconeActivite, IconeModifier],
  templateUrl: './fertilisation-liste.html',
})
export class FertilisationListe implements OnChanges, OnDestroy {
  @Input() plantationId = 0;
  @Input() cloturee = false;
  /** Changé par la fiche après un enregistrement pour recharger la liste. */
  @Input() actualisation = 0;
  /** Demande l'ouverture du panneau de saisie d'une nouvelle activité. */
  @Output() ajouter = new EventEmitter<void>();
  /** Demande l'ouverture du panneau de modification de l'activité indiquée. */
  @Output() modifier = new EventEmitter<number>();
  authService = inject(AuthService);
  private service = inject(FertilisationService);
  private requete?: Subscription;
  fertilisations = signal<FertilisationResponse[]>([]);
  page = signal(0);
  taille = signal(10);
  totalElements = signal(0);
  totalPages = signal(0);
  chargement = signal(false);
  erreur = signal('');

  ngOnChanges(): void {
    this.charger(0);
  }
  /** L'agriculteur saisit tant que la campagne est ouverte. */
  peutSaisir(): boolean {
    return this.authService.possedeRole('AGRICULTEUR') && !this.cloturee;
  }

  ngOnDestroy(): void {
    this.requete?.unsubscribe();
  }

  changerTaille(taille: number): void {
    this.taille.set(taille);
    this.charger(0);
  }

  charger(page: number = this.page()): void {
    this.requete?.unsubscribe();
    this.fertilisations.set([]);
    this.totalElements.set(0);
    this.totalPages.set(0);
    this.erreur.set('');
    if (!Number.isSafeInteger(this.plantationId) || this.plantationId <= 0) {
      this.chargement.set(false);
      this.erreur.set('Plantation invalide.');
      return;
    }
    this.chargement.set(true);
    this.requete = this.service.consulterPage(this.plantationId, page, this.taille()).subscribe({
      next: (donnees) => {
        this.chargement.set(false);
        if (page > 0 && donnees.contenu.length === 0) {
          this.charger(Math.max(0, donnees.totalPages - 1));
          return;
        }
        this.fertilisations.set(donnees.contenu);
        this.page.set(donnees.page);
        this.totalElements.set(donnees.totalElements);
        this.totalPages.set(donnees.totalPages);
      },
      error: (erreur: unknown) => {
        this.chargement.set(false);
        this.erreur.set(
          erreur instanceof HttpErrorResponse && erreur.status === 403
            ? 'Vous ne disposez plus des droits pour consulter ces fertilisations.'
            : 'Impossible de charger les fertilisations. Vérifiez votre connexion et votre session.',
        );
      },
    });
  }
}

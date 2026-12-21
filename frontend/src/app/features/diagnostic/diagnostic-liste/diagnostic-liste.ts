import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges, OnDestroy, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { DiagnosticResponse } from '../../../core/models/diagnostic';
import { DiagnosticService } from '../../../core/services/diagnostic';
import { Pagination } from '../../../shared/components/pagination/pagination';
import { DECISIONS_AVIS, ETATS_ANALYSE, messageErreurDiagnostic } from '../diagnostic-etats';

@Component({
  selector: 'app-diagnostic-liste',
  imports: [DatePipe, RouterLink, Pagination],
  templateUrl: './diagnostic-liste.html',
})
export class DiagnosticListe implements OnChanges, OnDestroy {
  @Input({ required: true }) plantationId!: number;
  private service = inject(DiagnosticService);
  private requete?: Subscription;

  etatsAnalyse = ETATS_ANALYSE;
  decisionsAvis = DECISIONS_AVIS;
  diagnostics = signal<DiagnosticResponse[]>([]);
  page = signal(0);
  taille = signal(10);
  totalElements = signal(0);
  totalPages = signal(0);
  chargement = signal(false);
  erreur = signal('');

  ngOnChanges(): void {
    this.charger(0);
  }

  charger(page: number): void {
    this.requete?.unsubscribe();
    this.diagnostics.set([]);
    this.erreur.set('');
    this.chargement.set(true);
    this.requete = this.service.consulterPage(this.plantationId, page, this.taille()).subscribe({
      next: (resultat) => {
        this.diagnostics.set(resultat.contenu);
        this.page.set(resultat.page);
        this.totalElements.set(resultat.totalElements);
        this.totalPages.set(resultat.totalPages);
        this.chargement.set(false);
      },
      error: (erreur: unknown) => {
        this.erreur.set(messageErreurDiagnostic(erreur, 'Cette plantation est introuvable.'));
        this.chargement.set(false);
      },
    });
  }

  changerTaille(taille: number): void {
    this.taille.set(taille);
    this.charger(0);
  }

  ngOnDestroy(): void {
    this.requete?.unsubscribe();
  }
}

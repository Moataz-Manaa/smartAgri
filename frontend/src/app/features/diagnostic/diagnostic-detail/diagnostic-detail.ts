import { DatePipe, PercentPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { DiagnosticResponse } from '../../../core/models/diagnostic';
import { AuthService } from '../../../core/services/auth';
import { DiagnosticService } from '../../../core/services/diagnostic';
import { DiagnosticAvis } from '../diagnostic-avis/diagnostic-avis';
import { DECISIONS_AVIS, ETATS_ANALYSE, messageErreurDiagnostic } from '../diagnostic-etats';

@Component({
  selector: 'app-diagnostic-detail',
  imports: [DatePipe, PercentPipe, RouterLink, DiagnosticAvis],
  templateUrl: './diagnostic-detail.html',
})
export class DiagnosticDetail implements OnInit, OnDestroy {
  private service = inject(DiagnosticService);
  private route = inject(ActivatedRoute);
  private navigation?: Subscription;
  private requete?: Subscription;
  private requetePhoto?: Subscription;

  etatsAnalyse = ETATS_ANALYSE;
  decisionsAvis = DECISIONS_AVIS;
  estAgronome = inject(AuthService).possedeRole('AGRONOME');
  diagnostic = signal<DiagnosticResponse | null>(null);
  photo = signal('');
  chargement = signal(false);
  chargementPhoto = signal(false);
  erreur = signal('');
  erreurPhoto = signal('');

  ngOnInit(): void {
    this.navigation = this.route.paramMap.subscribe((params) =>
      this.charger(Number(params.get('id'))),
    );
  }

  private charger(id: number): void {
    this.requete?.unsubscribe();
    this.requetePhoto?.unsubscribe();
    this.libererPhoto();
    this.diagnostic.set(null);
    this.erreur.set('');
    this.erreurPhoto.set('');
    this.chargementPhoto.set(false);

    if (!Number.isSafeInteger(id) || id <= 0) {
      this.chargement.set(false);
      this.erreur.set('Identifiant de diagnostic invalide.');
      return;
    }

    this.chargement.set(true);
    this.requete = this.service.consulterParId(id).subscribe({
      next: (resultat) => {
        this.diagnostic.set(resultat);
        this.chargement.set(false);
        this.chargerPhoto(id);
      },
      error: (erreur: unknown) => {
        this.erreur.set(messageErreurDiagnostic(erreur, 'Ce diagnostic est introuvable.'));
        this.chargement.set(false);
      },
    });
  }

  private chargerPhoto(id: number): void {
    this.chargementPhoto.set(true);
    this.requetePhoto = this.service.consulterPhoto(id).subscribe({
      next: (photo) => {
        this.photo.set(URL.createObjectURL(photo));
        this.chargementPhoto.set(false);
      },
      error: (erreur: unknown) => {
        this.chargementPhoto.set(false);
        if (
          erreur instanceof HttpErrorResponse &&
          (erreur.status === 401 || erreur.status === 403)
        ) {
          this.diagnostic.set(null);
          this.erreur.set(messageErreurDiagnostic(erreur, 'Ce diagnostic est introuvable.'));
          return;
        }
        this.erreurPhoto.set('La photo est indisponible.');
      },
    });
  }

  signalerPhotoIllisible(): void {
    this.libererPhoto();
    this.erreurPhoto.set('La photo est illisible.');
  }

  private libererPhoto(): void {
    const url = this.photo();
    if (url) URL.revokeObjectURL(url);
    this.photo.set('');
  }

  ngOnDestroy(): void {
    this.navigation?.unsubscribe();
    this.requete?.unsubscribe();
    this.requetePhoto?.unsubscribe();
    this.libererPhoto();
  }
}

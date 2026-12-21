import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  DestroyRef,
  EventEmitter,
  Input,
  OnDestroy,
  Output,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DiagnosticService } from '../../../core/services/diagnostic';

@Component({
  selector: 'app-diagnostic-formulaire',
  templateUrl: './diagnostic-formulaire.html',
})
export class DiagnosticFormulaire implements OnDestroy {
  @Input({ required: true }) plantationId!: number;
  @Output() diagnosticCree = new EventEmitter<void>();
  /** Dans le panneau de la fiche, le titre est déjà affiché et la carte est inutile. */
  @Input() dansPanneau = false;

  private service = inject(DiagnosticService);
  private destruction = inject(DestroyRef);
  private tailleMax = 5 * 1024 * 1024;

  photo = signal<File | null>(null);
  apercu = signal('');
  envoi = signal(false);
  erreur = signal('');
  confirmation = signal('');

  choisirPhoto(champ: HTMLInputElement): void {
    if (this.envoi()) return;

    this.effacerApercu();
    this.erreur.set('');
    this.confirmation.set('');

    const photo = champ.files?.[0];
    if (!photo) return;

    const erreur = this.verifierPhoto(photo);
    if (erreur) {
      champ.value = '';
      this.erreur.set(erreur);
      return;
    }

    this.photo.set(photo);
    this.apercu.set(URL.createObjectURL(photo));
  }

  retirerPhoto(champ: HTMLInputElement): void {
    this.effacerApercu();
    champ.value = '';
    this.erreur.set('');
  }

  signalerPhotoIllisible(champ: HTMLInputElement): void {
    this.retirerPhoto(champ);
    this.erreur.set('La photo est illisible. Choisissez une autre image.');
  }

  envoyer(event: Event, champ: HTMLInputElement): void {
    event.preventDefault();
    const photo = this.photo();
    if (photo === null || this.envoi()) return;

    this.erreur.set('');
    this.confirmation.set('');
    this.envoi.set(true);
    this.service
      .creer(this.plantationId, photo)
      .pipe(takeUntilDestroyed(this.destruction))
      .subscribe({
        next: () => {
          this.envoi.set(false);
          this.retirerPhoto(champ);
          this.confirmation.set('Demande enregistrée. L’agronome pourra examiner la photo.');
          this.diagnosticCree.emit();
        },
        error: (erreur: unknown) => {
          this.envoi.set(false);
          this.erreur.set(this.messageErreur(erreur));
        },
      });
  }

  ngOnDestroy(): void {
    this.effacerApercu();
  }

  private verifierPhoto(photo: File): string {
    if (photo.size === 0) return 'Le fichier est vide. Choisissez une photo.';
    if (photo.size > this.tailleMax) return 'La photo ne doit pas dépasser 5 Mo.';

    const formatValide =
      photo.type === 'image/jpeg' ||
      photo.type === 'image/png' ||
      (photo.type === '' && /\.(jpe?g|png)$/i.test(photo.name));
    return formatValide ? '' : 'Choisissez une photo au format JPEG ou PNG.';
  }

  private effacerApercu(): void {
    const url = this.apercu();
    if (url) URL.revokeObjectURL(url);
    this.apercu.set('');
    this.photo.set(null);
  }

  private messageErreur(erreur: unknown): string {
    if (erreur instanceof HttpErrorResponse) {
      if (erreur.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
      if (erreur.status === 403) return 'Vous ne disposez plus des droits pour cette plantation.';
      if (erreur.status === 404) return 'Cette plantation est introuvable.';
      if (erreur.status === 413) return 'La photo ne doit pas dépasser 5 Mo.';
      if (erreur.status === 400 && typeof erreur.error?.message === 'string') {
        return erreur.error.message;
      }
    }
    return 'Impossible de confirmer l’envoi. Vérifiez votre connexion et votre session.';
  }
}

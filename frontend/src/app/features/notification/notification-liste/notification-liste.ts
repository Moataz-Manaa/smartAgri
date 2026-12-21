import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { NotificationResponse, TypeNotification } from '../../../core/models/notification';
import { NotificationService } from '../../../core/services/notification';
import { Pagination } from '../../../shared/components/pagination/pagination';

/** Libellé court et couleurs de la pastille de chaque type. */
const APPARENCE: Record<TypeNotification, { libelle: string; pastille: string }> = {
  AVIS_DIAGNOSTIC: { libelle: 'Avis', pastille: 'bg-emerald-50 text-emerald-800' },
  DIAGNOSTIC_A_EXAMINER: { libelle: 'Diagnostic', pastille: 'bg-violet-50 text-violet-800' },
  ALERTE_CRITIQUE: { libelle: 'Alerte', pastille: 'bg-red-50 text-red-800' },
};

@Component({
  selector: 'app-notification-liste',
  imports: [DatePipe, Pagination],
  templateUrl: './notification-liste.html',
})
export class NotificationListe implements OnInit {
  private notificationService = inject(NotificationService);
  private router = inject(Router);

  readonly apparence = APPARENCE;
  notifications = signal<NotificationResponse[]>([]);
  page = signal(0);
  taille = signal(10);
  totalElements = signal(0);
  totalPages = signal(0);
  chargement = signal(true);
  erreur = signal('');
  nonLues = this.notificationService.nonLues;

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set('');
    this.notificationService.consulterPage(this.page(), this.taille()).subscribe({
      next: (resultat) => {
        this.notifications.set(resultat.contenu);
        this.totalElements.set(resultat.totalElements);
        this.totalPages.set(resultat.totalPages);
        this.chargement.set(false);
      },
      error: () => {
        this.erreur.set('Impossible de charger les notifications. Réessayez dans un instant.');
        this.chargement.set(false);
      },
    });
  }

  ouvrir(notification: NotificationResponse): void {
    if (notification.dateLecture !== null) {
      this.router.navigateByUrl(notification.lien);
      return;
    }
    // La page est ouverte même si l'enregistrement de la lecture échoue.
    this.notificationService.marquerLue(notification.id).subscribe({
      next: () => this.router.navigateByUrl(notification.lien),
      error: () => this.router.navigateByUrl(notification.lien),
    });
  }

  toutMarquerCommeLu(): void {
    this.erreur.set('');
    this.notificationService.marquerToutesLues().subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Les notifications n’ont pas pu être marquées comme lues.'),
    });
  }

  changerPage(page: number): void {
    this.page.set(page);
    this.charger();
  }

  changerTaille(taille: number): void {
    this.taille.set(taille);
    this.page.set(0);
    this.charger();
  }
}

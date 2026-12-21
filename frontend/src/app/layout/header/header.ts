import { afterNextRender, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { AuthService } from '../../core/services/auth';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { NotificationService } from '../../core/services/notification';

// Le nombre de notifications est relu à chaque page et, sur une même page, toutes les minutes.
const INTERVALLE_COMPTEUR_MS = 60_000;

@Component({
  selector: 'app-header',
  imports: [RouterLink],
  templateUrl: './header.html',
  styleUrl: './header.css',
})
export class Header {
  authService = inject(AuthService);

  notificationService = inject(NotificationService);

  private router = inject(Router);

  private destroyRef = inject(DestroyRef);

  pret = signal(false);

  erreur = signal('');

  constructor() {
    afterNextRender(() => {
      this.pret.set(true);
      this.actualiserNotifications();
      this.router.events
        .pipe(
          filter((evenement) => evenement instanceof NavigationEnd),
          takeUntilDestroyed(this.destroyRef),
        )
        .subscribe(() => this.actualiserNotifications());
      const minuterie = setInterval(() => this.actualiserNotifications(), INTERVALLE_COMPTEUR_MS);
      this.destroyRef.onDestroy(() => clearInterval(minuterie));
    });
  }

  libelleNotifications(): string {
    const nombre = this.notificationService.nonLues();
    if (nombre === 0) return 'Notifications, aucune non lue';
    return 'Notifications, ' + nombre + (nombre === 1 ? ' non lue' : ' non lues');
  }

  private actualiserNotifications(): void {
    if (this.authService.estConnecte()) {
      this.notificationService.actualiserCompteur();
    }
  }

  async connecter(): Promise<void> {
    this.erreur.set('');

    // Revenir sur la page affichée ; depuis /connexion, sur la page qui y a mené.
    const adresse = this.router.parseUrl(this.router.url);
    const surConnexion = adresse.root.children['primary']?.segments[0]?.path === 'connexion';
    const retour = surConnexion ? adresse.queryParamMap.get('retour') : this.router.url;

    try {
      await this.authService.connecter(retour);
    } catch {
      this.erreur.set('La connexion a échoué. Réessaie.');
    }
  }

  async deconnecter(): Promise<void> {
    this.erreur.set('');

    try {
      await this.authService.deconnecter();
    } catch {
      this.erreur.set('La déconnexion a échoué. Réessaie.');
    }
  }
}

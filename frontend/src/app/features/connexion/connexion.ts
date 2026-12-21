import { Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { adresseDeRetour, AuthService } from '../../core/services/auth';

@Component({
  selector: 'app-connexion',
  imports: [],
  templateUrl: './connexion.html',
  styleUrl: './connexion.css',
})
export class Connexion implements OnInit {
  private authService = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  redirection = signal(false);
  erreur = signal('');

  ngOnInit(): void {
    // Une personne déjà connectée n'a rien à faire ici : elle rejoint la page demandée.
    if (this.authService.estConnecte()) {
      void this.router.navigateByUrl(adresseDeRetour(this.retour()));
    }
  }

  async connecter(): Promise<void> {
    this.erreur.set('');
    this.redirection.set(true);

    try {
      await this.authService.connecter(this.retour());
    } catch {
      this.redirection.set(false);
      this.erreur.set('Le service de connexion est indisponible. Réessayez dans un instant.');
    }
  }

  private retour(): string | null {
    return this.route.snapshot.queryParamMap.get('retour');
  }
}

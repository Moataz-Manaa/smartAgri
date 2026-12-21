import { Component, inject, OnInit, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';

import { UtilisateurResponse } from '../../../core/models/utilisateur';
import { UtilisateurService } from '../../../core/services/utilisateur';
import { RouterLink } from '@angular/router';
import { Pagination } from '../../../shared/components/pagination/pagination';
import { IconeModifier } from '../../../shared/components/icone-modifier/icone-modifier';

@Component({
  selector: 'app-utilisateur-liste',
  imports: [RouterLink, Pagination, IconeModifier],
  templateUrl: './utilisateur-liste.html',
  styleUrl: './utilisateur-liste.css',
})
export class UtilisateurListe implements OnInit {
  private utilisateurService = inject(UtilisateurService);

  utilisateurs = signal<UtilisateurResponse[]>([]);
  page = signal(0);
  taille = signal(10);
  totalElements = signal(0);
  totalPages = signal(0);

  changerTaille(taille: number): void {
    this.taille.set(taille);
    this.chargerUtilisateurs(0);
  }

  chargement = signal(false);

  utilisateurEnCours = signal<number | null>(null);
  // Distingue le renvoi d'invitation du changement d'état, pour animer la bonne icône.
  invitationEnCours = signal(false);

  erreur = signal('');

  message = signal('');

  /** Avertissement lorsqu'un compte est créé mais que l'invitation n'est pas partie. */
  avertissement = signal('');

  ngOnInit(): void {
    this.chargerUtilisateurs();
    // Le message laissé par le formulaire de création n'est affiché qu'une fois.
    const creation = this.utilisateurService.messageCreation();
    if (creation !== null) {
      this.utilisateurService.messageCreation.set(null);
      if (creation.succes) {
        this.message.set(creation.texte);
      } else {
        this.avertissement.set(creation.texte);
      }
    }
  }

  chargerUtilisateurs(page: number = this.page()): void {
    if (this.chargement() && this.totalPages() > 0) return;
    if (this.utilisateurEnCours() !== null) {
      return;
    }

    this.chargement.set(true);
    this.erreur.set('');
    this.utilisateurs.set([]);

    this.utilisateurService.consulterPage(page, this.taille()).subscribe({
      next: (donnees) => {
        this.chargement.set(false);
        if (page > 0 && donnees.contenu.length === 0) {
          this.chargerUtilisateurs(Math.max(0, donnees.totalPages - 1));
          return;
        }
        this.utilisateurs.set(donnees.contenu);
        this.page.set(donnees.page);
        this.totalElements.set(donnees.totalElements);
        this.totalPages.set(donnees.totalPages);
        this.chargement.set(false);
      },

      error: (erreur: unknown) => {
        this.chargement.set(false);
        this.afficherErreur(erreur);
      },
    });
  }

  changerEtat(utilisateur: UtilisateurResponse): void {
    if (this.chargement() || this.utilisateurEnCours() !== null) {
      return;
    }

    this.effacerMessages();
    this.utilisateurEnCours.set(utilisateur.id);

    let operation = this.utilisateurService.activer(utilisateur.id);

    if (utilisateur.actif) {
      operation = this.utilisateurService.desactiver(utilisateur.id);
    }

    operation.subscribe({
      next: (utilisateurModifie) => {
        const nouvelleListe: UtilisateurResponse[] = [];

        for (const element of this.utilisateurs()) {
          if (element.id === utilisateurModifie.id) {
            nouvelleListe.push(utilisateurModifie);
          } else {
            nouvelleListe.push(element);
          }
        }

        this.utilisateurs.set(nouvelleListe);
        this.utilisateurEnCours.set(null);

        if (utilisateurModifie.actif) {
          this.message.set('Le compte a été activé.');
        } else {
          this.message.set('Le compte a été désactivé dans Keycloak.');
        }
      },

      error: (erreur: unknown) => {
        this.utilisateurEnCours.set(null);
        this.afficherErreur(erreur);
      },
    });
  }

  /** Renvoie l'invitation, par exemple lorsque le lien de 3 jours a expiré. */
  renvoyerInvitation(utilisateur: UtilisateurResponse): void {
    if (this.chargement() || this.utilisateurEnCours() !== null) {
      return;
    }

    this.effacerMessages();
    this.utilisateurEnCours.set(utilisateur.id);
    this.invitationEnCours.set(true);

    this.utilisateurService.envoyerInvitation(utilisateur.id).subscribe({
      next: () => {
        this.utilisateurEnCours.set(null);
        this.invitationEnCours.set(false);
        this.message.set(
          'Invitation renvoyée à ' + utilisateur.email + '. Le nouveau lien est valable 3 jours.',
        );
      },

      error: (erreur: unknown) => {
        this.utilisateurEnCours.set(null);
        this.invitationEnCours.set(false);
        if (erreur instanceof HttpErrorResponse && erreur.status === 409) {
          this.erreur.set('Activez le compte avant de renvoyer l’invitation.');
        } else if (erreur instanceof HttpErrorResponse && erreur.status === 503) {
          this.erreur.set(
            'L’e-mail d’invitation n’a pas pu partir. Vérifiez le serveur d’e-mail et réessayez.',
          );
        } else {
          this.afficherErreur(erreur);
        }
      },
    });
  }

  private effacerMessages(): void {
    this.erreur.set('');
    this.message.set('');
    this.avertissement.set('');
  }

  private afficherErreur(erreur: unknown): void {
    if (erreur instanceof HttpErrorResponse) {
      if (erreur.status === 401) {
        this.erreur.set('Session invalide. Connecte-toi à nouveau.');
      } else if (erreur.status === 403) {
        this.erreur.set('Tu ne disposes pas des permissions nécessaires.');
      } else if (erreur.status === 404) {
        this.erreur.set('Un profil ou un compte Keycloak est introuvable.');
      } else if (erreur.status === 409) {
        this.erreur.set('Les données du compte sont incohérentes. Vérifie ses rôles.');
      } else if (erreur.status === 0) {
        this.erreur.set('Impossible de joindre le backend.');
      } else {
        this.erreur.set('Opération non confirmée. Actualise pour vérifier l’état des comptes.');
      }
    } else {
      this.erreur.set('Vérifie ta session et réessaie.');
    }
  }
}

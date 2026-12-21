import { Router, UrlTree } from '@angular/router';

import { AuthService } from '../services/auth';

/**
 * Page à ouvrir lorsqu'une route est refusée :
 * - sans session, la page de connexion, qui ramènera ensuite à l'adresse demandée ;
 * - avec une session sans les droits, la page d'accès réservé.
 */
export function redirigerSansAcces(
  authService: AuthService,
  router: Router,
  adresseDemandee: string,
): UrlTree {
  if (!authService.estConnecte()) {
    return router.createUrlTree(['/connexion'], {
      queryParams: { retour: adresseDemandee },
    });
  }

  return router.createUrlTree(['/acces-refuse']);
}

import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '../services/auth';
import { redirigerSansAcces } from './redirection';

export const adminGuard: CanActivateFn = (_route, etat) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.estConnecte() && authService.possedeRole('ADMIN')) {
    return true;
  }

  return redirigerSansAcces(authService, router, etat.url);
};

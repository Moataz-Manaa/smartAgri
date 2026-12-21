import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth';
import { redirigerSansAcces } from './redirection';

export const agriculteurGuard: CanActivateFn = (_route, etat) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  if (authService.estConnecte() && authService.possedeRole('AGRICULTEUR')) return true;
  return redirigerSansAcces(authService, router, etat.url);
};

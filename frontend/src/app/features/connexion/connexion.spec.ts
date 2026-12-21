import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { routes } from '../../app.routes';
import { adresseDeRetour, AuthService } from '../../core/services/auth';
import { Connexion } from './connexion';

describe('Page de connexion', () => {
  let connecte: boolean;
  let connecter: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    connecte = false;
    connecter = vi.fn().mockResolvedValue(undefined);

    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        {
          provide: AuthService,
          useValue: {
            estConnecte: () => connecte,
            possedeRole: () => false,
            connecter,
          },
        },
      ],
    });
  });

  function bouton(navigation: RouterTestingHarness): HTMLButtonElement {
    return navigation.routeNativeElement!.querySelector('button')!;
  }

  it('mène un visiteur vers la connexion en gardant la page demandée', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/plantations/2', Connexion);

    expect(TestBed.inject(Router).url).toBe('/connexion?retour=%2Fplantations%2F2');
    expect(navigation.routeNativeElement!.textContent).toContain(
      'Bienvenue dans votre espace agricole',
    );

    bouton(navigation).click();
    await navigation.fixture.whenStable();

    expect(connecter).toHaveBeenCalledWith('/plantations/2');
  });

  it('affiche une erreur lorsque Keycloak ne répond pas', async () => {
    connecter.mockRejectedValue(new Error('indisponible'));
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/connexion', Connexion);

    bouton(navigation).click();
    await navigation.fixture.whenStable();
    navigation.detectChanges();

    expect(navigation.routeNativeElement!.querySelector('[role=alert]')?.textContent).toContain(
      'Le service de connexion est indisponible',
    );
    expect(bouton(navigation).disabled).toBe(false);
  });

  it('renvoie une personne déjà connectée vers la page demandée', async () => {
    connecte = true;
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/connexion?retour=%2Facces-refuse');
    await navigation.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/acces-refuse');
  });

  it('n’accepte comme retour que les pages de l’application', () => {
    expect(adresseDeRetour('/parcelles/1?page=2')).toBe('/parcelles/1?page=2');
    expect(adresseDeRetour(null)).toBe('/accueil');
    expect(adresseDeRetour('https://exemple.com')).toBe('/accueil');
    expect(adresseDeRetour('//exemple.com')).toBe('/accueil');
    expect(adresseDeRetour('/\\exemple.com')).toBe('/accueil');
    expect(adresseDeRetour('/connexion?retour=/accueil')).toBe('/accueil');
  });
});

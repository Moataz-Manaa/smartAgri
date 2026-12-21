import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { routes } from '../../app.routes';
import { AuthService } from '../../core/services/auth';
import { UtilisateurService } from '../../core/services/utilisateur';
import { MessageCreation, UtilisateurResponse } from '../../core/models/utilisateur';
import { UtilisateurFormulaire } from './utilisateur-formulaire/utilisateur-formulaire';
import { UtilisateurListe } from './utilisateur-liste/utilisateur-liste';

describe('Comptes utilisateurs et invitation par e-mail', () => {
  let utilisateur: UtilisateurResponse;
  let service: {
    consulterPage: ReturnType<typeof vi.fn>;
    consulterParId: ReturnType<typeof vi.fn>;
    creer: ReturnType<typeof vi.fn>;
    modifier: ReturnType<typeof vi.fn>;
    activer: ReturnType<typeof vi.fn>;
    desactiver: ReturnType<typeof vi.fn>;
    envoyerInvitation: ReturnType<typeof vi.fn>;
    messageCreation: ReturnType<typeof signal<MessageCreation | null>>;
  };

  beforeEach(() => {
    utilisateur = {
      id: 4,
      keycloakId: 'kc-4',
      username: 'ahmed.ali',
      nom: 'Ali',
      prenom: 'Ahmed',
      email: 'ahmed@example.test',
      role: 'AGRICULTEUR',
      actif: true,
    };
    service = {
      consulterPage: vi.fn(() =>
        of({ contenu: [utilisateur], page: 0, taille: 10, totalElements: 1, totalPages: 1 }),
      ),
      consulterParId: vi.fn(() => of(utilisateur)),
      creer: vi.fn(() => of({ ...utilisateur, invitationEnvoyee: true })),
      modifier: vi.fn(() => of(utilisateur)),
      activer: vi.fn(),
      desactiver: vi.fn(),
      envoyerInvitation: vi.fn(() => of(undefined)),
      messageCreation: signal<MessageCreation | null>(null),
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        {
          provide: AuthService,
          useValue: { estConnecte: () => true, possedeRole: (role: string) => role === 'ADMIN' },
        },
        { provide: UtilisateurService, useValue: service },
      ],
    });
  });

  function saisir(page: HTMLElement, id: string, valeur: string): void {
    const champ = page.querySelector<HTMLInputElement | HTMLSelectElement>('#' + id)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  async function remplirEtCreer(navigation: RouterTestingHarness): Promise<void> {
    const page = navigation.routeNativeElement!;
    saisir(page, 'username', 'ahmed.ali');
    saisir(page, 'nom', 'Ali');
    saisir(page, 'prenom', 'Ahmed');
    saisir(page, 'email', 'ahmed@example.test');
    saisir(page, 'role', 'AGRICULTEUR');
    await navigation.fixture.whenStable();
    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await navigation.fixture.whenStable();
  }

  it('crée le compte sans mot de passe et annonce l’invitation', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/utilisateurs/nouveau', UtilisateurFormulaire);
    expect(navigation.routeNativeElement!.querySelector('input[type="password"]')).toBeNull();
    expect(navigation.routeNativeElement!.textContent).toContain('Invitation par e-mail');

    await remplirEtCreer(navigation);

    expect(service.creer).toHaveBeenCalledWith({
      username: 'ahmed.ali',
      nom: 'Ali',
      prenom: 'Ahmed',
      email: 'ahmed@example.test',
      role: 'AGRICULTEUR',
    });
    expect(TestBed.inject(Router).url).toBe('/utilisateurs');
    const message = navigation.routeNativeElement!.querySelector('[role="status"]')!;
    expect(message.textContent).toContain('Une invitation a été envoyée à ahmed@example.test');
    // Le message n'est affiché qu'une fois.
    expect(service.messageCreation()).toBeNull();
  });

  it('prévient l’administrateur lorsque l’invitation n’est pas partie', async () => {
    service.creer.mockReturnValueOnce(of({ ...utilisateur, invitationEnvoyee: false }));
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/utilisateurs/nouveau', UtilisateurFormulaire);

    await remplirEtCreer(navigation);

    expect(navigation.routeNativeElement!.querySelector('[role="alert"]')!.textContent).toContain(
      'l’e-mail d’invitation n’a pas pu partir',
    );
  });

  it('renvoie l’invitation depuis la liste', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/utilisateurs', UtilisateurListe);
    const bouton = navigation.routeNativeElement!.querySelector<HTMLButtonElement>(
      'button[aria-label="Renvoyer l’invitation à ahmed.ali"]',
    )!;

    bouton.click();
    await navigation.fixture.whenStable();

    expect(service.envoyerInvitation).toHaveBeenCalledWith(4);
    expect(navigation.routeNativeElement!.textContent).toContain(
      'Invitation renvoyée à ahmed@example.test',
    );
  });

  it('n’offre pas le renvoi pour un compte désactivé et explique un échec d’envoi', async () => {
    const desactive = { ...utilisateur, id: 5, username: 'ancien', actif: false };
    service.consulterPage.mockReturnValue(
      of({
        contenu: [utilisateur, desactive],
        page: 0,
        taille: 10,
        totalElements: 2,
        totalPages: 1,
      }),
    );
    service.envoyerInvitation.mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 503 })),
    );
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/utilisateurs', UtilisateurListe);
    const page = navigation.routeNativeElement!;
    expect(page.querySelector('button[aria-label="Renvoyer l’invitation à ancien"]')).toBeNull();

    page
      .querySelector<HTMLButtonElement>('button[aria-label="Renvoyer l’invitation à ahmed.ali"]')!
      .click();
    await navigation.fixture.whenStable();

    expect(page.querySelector('[role="alert"]')!.textContent).toContain(
      'L’e-mail d’invitation n’a pas pu partir',
    );
  });

  it('active et désactive un compte avec une icône qui garde son libellé', async () => {
    const desactive = { ...utilisateur, id: 5, username: 'ancien', actif: false };
    service.consulterPage.mockReturnValue(
      of({
        contenu: [utilisateur, desactive],
        page: 0,
        taille: 10,
        totalElements: 2,
        totalPages: 1,
      }),
    );
    service.desactiver.mockReturnValue(of({ ...utilisateur, actif: false }));
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/utilisateurs', UtilisateurListe);
    const page = navigation.routeNativeElement!;

    const activer = page.querySelector<HTMLButtonElement>('button[aria-label="Activer ancien"]')!;
    expect(activer.title).toBe('Activer le compte');
    expect(activer.textContent!.trim()).toBe('');
    const desactiver = page.querySelector<HTMLButtonElement>(
      'button[aria-label="Désactiver ahmed.ali"]',
    )!;
    expect(desactiver.title).toBe('Désactiver le compte');
    expect(desactiver.textContent!.trim()).toBe('');
    const invitation = page.querySelector<HTMLButtonElement>(
      'button[aria-label="Renvoyer l’invitation à ahmed.ali"]',
    )!;
    expect(invitation.title).toContain('Renvoyer l’invitation');
    expect(invitation.textContent!.trim()).toBe('');

    desactiver.click();
    await navigation.fixture.whenStable();

    expect(service.desactiver).toHaveBeenCalledWith(4);
    expect(page.querySelector('button[aria-label="Activer ahmed.ali"]')).not.toBeNull();
  });
});

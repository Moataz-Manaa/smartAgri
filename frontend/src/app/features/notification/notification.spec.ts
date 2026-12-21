import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { routes } from '../../app.routes';
import { NotificationResponse } from '../../core/models/notification';
import { AuthService } from '../../core/services/auth';
import { NotificationService } from '../../core/services/notification';
import { Header } from '../../layout/header/header';
import { NotificationListe } from './notification-liste/notification-liste';

describe('Notifications dans l’application', () => {
  let service: {
    nonLues: ReturnType<typeof signal<number>>;
    consulterPage: ReturnType<typeof vi.fn>;
    actualiserCompteur: ReturnType<typeof vi.fn>;
    marquerLue: ReturnType<typeof vi.fn>;
    marquerToutesLues: ReturnType<typeof vi.fn>;
  };
  let avis: NotificationResponse;
  let alerte: NotificationResponse;

  beforeEach(() => {
    avis = {
      id: 1,
      type: 'AVIS_DIAGNOSTIC',
      titre: 'Avis reçu sur votre diagnostic',
      message: 'Ayoub Saidi : proposition confirmée (Septoriose), plantation « tomate Marmande ».',
      lien: '/diagnostics/7',
      dateCreation: '2026-12-10T22:47:00Z',
      dateLecture: null,
    };
    alerte = {
      id: 2,
      type: 'ALERTE_CRITIQUE',
      titre: 'Alerte météo critique',
      message: 'Parcelle « parcelle 1 » : gel, à partir du 11/12/2026 à 03:00 UTC.',
      lien: '/alertes/4',
      dateCreation: '2026-12-09T10:00:00Z',
      dateLecture: '2026-12-09T11:00:00Z',
    };
    service = {
      nonLues: signal(1),
      consulterPage: vi.fn(() =>
        of({ contenu: [avis, alerte], page: 0, taille: 10, totalElements: 2, totalPages: 1 }),
      ),
      actualiserCompteur: vi.fn(),
      marquerLue: vi.fn(() => of(undefined)),
      marquerToutesLues: vi.fn(() => of(undefined)),
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        {
          provide: AuthService,
          useValue: {
            estConnecte: () => true,
            possedeRole: (role: string) => role === 'AGRICULTEUR',
            obtenirNomUtilisateur: () => 'oussema',
          },
        },
        { provide: NotificationService, useValue: service },
      ],
    });
  });

  it('liste les notifications en distinguant les non lues', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/notifications', NotificationListe);
    const page = navigation.routeNativeElement!;

    expect(page.textContent).toContain('1 notification non lue.');
    const elements = page.querySelectorAll('li');
    expect(elements).toHaveLength(2);
    expect(elements[0].textContent).toContain('Avis reçu sur votre diagnostic');
    expect(elements[0].textContent).toContain('(non lue)');
    expect(elements[1].textContent).not.toContain('(non lue)');
  });

  it('marque la notification comme lue et ouvre la page liée', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/notifications', NotificationListe);
    const navigateur = TestBed.inject(Router);
    const ouvrir = vi.spyOn(navigateur, 'navigateByUrl').mockResolvedValue(true);

    navigation.routeNativeElement!.querySelectorAll<HTMLButtonElement>('li button')[0].click();
    expect(service.marquerLue).toHaveBeenCalledWith(1);
    expect(ouvrir).toHaveBeenCalledWith('/diagnostics/7');

    // Une notification déjà lue s'ouvre sans nouvel enregistrement.
    navigation.routeNativeElement!.querySelectorAll<HTMLButtonElement>('li button')[1].click();
    expect(service.marquerLue).toHaveBeenCalledTimes(1);
    expect(ouvrir).toHaveBeenCalledWith('/alertes/4');
  });

  it('marque toutes les notifications comme lues', async () => {
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/notifications', NotificationListe);
    const bouton = [...navigation.routeNativeElement!.querySelectorAll('button')].find(
      (element) => element.textContent?.trim() === 'Tout marquer comme lu',
    )!;

    bouton.click();

    expect(service.marquerToutesLues).toHaveBeenCalled();
    expect(service.consulterPage).toHaveBeenCalledTimes(2);
  });

  it('explique ce qui arrivera quand il n’y a aucune notification', async () => {
    service.nonLues.set(0);
    service.consulterPage.mockReturnValue(
      of({ contenu: [], page: 0, taille: 10, totalElements: 0, totalPages: 0 }),
    );
    const navigation = await RouterTestingHarness.create();
    await navigation.navigateByUrl('/notifications', NotificationListe);
    const page = navigation.routeNativeElement!;

    expect(page.textContent).toContain('Aucune notification pour le moment');
    expect(page.textContent).toContain('aucune notification non lue');
    expect(page.textContent).not.toContain('Tout marquer comme lu');
  });

  it('affiche le nombre de non lues sur la cloche de l’en-tête', async () => {
    service.nonLues.set(3);
    const fixture = TestBed.createComponent(Header);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const cloche = fixture.nativeElement.querySelector('a[href="/notifications"]') as HTMLElement;

    expect(cloche.getAttribute('aria-label')).toBe('Notifications, 3 non lues');
    expect(
      cloche.querySelector('[data-testid="pastille-notifications"]')!.textContent!.trim(),
    ).toBe('3');
    expect(service.actualiserCompteur).toHaveBeenCalled();

    service.nonLues.set(0);
    fixture.detectChanges();
    expect(cloche.getAttribute('aria-label')).toBe('Notifications, aucune non lue');
    expect(cloche.querySelector('[data-testid="pastille-notifications"]')).toBeNull();
  });
});

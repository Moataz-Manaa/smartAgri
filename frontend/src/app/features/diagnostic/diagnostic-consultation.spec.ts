import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { routes } from '../../app.routes';
import { authInterceptor } from '../../core/interceptors/auth-interceptor';
import { DiagnosticResponse } from '../../core/models/diagnostic';
import { AuthService } from '../../core/services/auth';
import { DiagnosticDetail } from './diagnostic-detail/diagnostic-detail';
import { DiagnosticListe } from './diagnostic-liste/diagnostic-liste';

describe('Consultation des diagnostics', () => {
  const url = 'http://localhost:8081/api/diagnostics';
  const demande: DiagnosticResponse = {
    id: 15,
    plantationId: 9,
    dateDemande: '2026-11-27T10:00:00Z',
    auteurNom: 'Test',
    auteurPrenom: 'Amira',
    statutAnalyse: 'A_EXAMINER',
    categoriePredite: 'Septoriose',
    score: 0.87,
    versionModele: 'mobilenetv2-v1-epoque23',
    decisionAvis: null,
    categorieRetenue: null,
    commentaireAvis: null,
    recommandation: null,
    auteurAvisNom: null,
    auteurAvisPrenom: null,
    dateAvis: null,
  };
  const photo = new Blob(['image test'], { type: 'image/jpeg' });
  const creerUrl = vi.fn(() => 'blob:photo-diagnostic');
  const revoquerUrl = vi.fn();
  let http: HttpTestingController;
  let roleConnecte: string;
  let detruire: () => void;

  beforeEach(() => {
    detruire = () => {};
    roleConnecte = 'AGRICULTEUR';
    creerUrl.mockClear();
    revoquerUrl.mockClear();
    vi.stubGlobal(
      'URL',
      class extends URL {
        static override createObjectURL = creerUrl;
        static override revokeObjectURL = revoquerUrl;
      },
    );
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: {
            estConnecte: () => true,
            possedeRole: (role: string) => role === roleConnecte,
            obtenirToken: async () => 'jeton-de-test',
          },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    detruire();
    http.verify();
    vi.unstubAllGlobals();
  });

  async function ouvrirDetail(id: number): Promise<RouterTestingHarness> {
    const navigation = await RouterTestingHarness.create();
    detruire = () => navigation.fixture.destroy();
    await navigation.navigateByUrl('/diagnostics/' + id, DiagnosticDetail);
    await navigation.fixture.whenStable();
    return navigation;
  }

  it('charge la page de la plantation et masque son contenu si l’accès est retiré', async () => {
    const fixture = TestBed.createComponent(DiagnosticListe);
    detruire = () => fixture.destroy();
    fixture.componentRef.setInput('plantationId', 9);
    fixture.detectChanges();
    await fixture.whenStable();
    const requete = http.expectOne(url + '/pagination?plantationId=9&page=0&taille=10');
    expect(requete.request.headers.get('Authorization')).toBe('Bearer jeton-de-test');
    requete.flush({ contenu: [demande], page: 0, taille: 10, totalElements: 11, totalPages: 2 });
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.querySelector('a[href="/diagnostics/15"]')).not.toBeNull();
    expect(page.textContent).toContain('Proposition du modèle');
    expect(page.textContent).toContain('Septoriose');

    const boutons = Array.from(page.querySelectorAll<HTMLButtonElement>('app-pagination button'));
    boutons.find((bouton) => bouton.textContent?.includes('Suivant'))!.click();
    await fixture.whenStable();
    http
      .expectOne(url + '/pagination?plantationId=9&page=1&taille=10')
      .flush({}, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('droits');
    expect(page.querySelector('a[href="/diagnostics/15"]')).toBeNull();
  });

  it('affiche le résultat et charge la photo en Blob avec le jeton', async () => {
    const navigation = await ouvrirDetail(15);
    http.expectOne(url + '/15').flush(demande);
    await navigation.fixture.whenStable();
    const requete = http.expectOne(url + '/15/photo');
    expect(requete.request.headers.get('Authorization')).toBe('Bearer jeton-de-test');
    expect(requete.request.responseType).toBe('blob');
    requete.flush(photo);
    navigation.fixture.detectChanges();
    const page = navigation.routeNativeElement!;
    expect(page.querySelector('img')?.getAttribute('src')).toBe('blob:photo-diagnostic');
    expect(page.querySelector('a[href="/plantations/9"]')).not.toBeNull();
    expect(page.textContent).toContain('Septoriose');
    expect(page.textContent).toContain('87%');
    expect(page.textContent).toContain('En attente d’un avis agronomique');

    await navigation.navigateByUrl('/diagnostics/16', DiagnosticDetail);
    await navigation.fixture.whenStable();
    expect(revoquerUrl).toHaveBeenCalledWith('blob:photo-diagnostic');
    http.expectOne(url + '/16').flush({}, { status: 403, statusText: 'Forbidden' });
    navigation.fixture.detectChanges();
    expect(navigation.routeNativeElement?.querySelector('[role="alert"]')?.textContent).toContain(
      'droits',
    );
    expect(navigation.routeNativeElement?.querySelector('img')).toBeNull();
    http.expectNone(url + '/16/photo');
  });

  it('affiche un résultat incertain sans catégorie et signale une photo manquante', async () => {
    const navigation = await ouvrirDetail(15);
    http.expectOne(url + '/15').flush({
      ...demande,
      statutAnalyse: 'RESULTAT_INCERTAIN',
      categoriePredite: null,
      score: null,
    });
    await navigation.fixture.whenStable();
    http.expectOne(url + '/15/photo').flush(null, { status: 404, statusText: 'Not Found' });
    navigation.fixture.detectChanges();
    const page = navigation.routeNativeElement!;
    expect(page.textContent).toContain('Résultat incertain');
    expect(page.textContent).toContain('En attente d’un avis agronomique');
    expect(page.textContent).toContain('La photo est indisponible');
    expect(page.textContent).not.toContain('Catégorie proposée');
    expect(page.textContent).not.toContain('Score du modèle');
  });

  it('efface le détail si l’accès est retiré au moment de charger la photo', async () => {
    const navigation = await ouvrirDetail(15);
    http.expectOne(url + '/15').flush(demande);
    await navigation.fixture.whenStable();
    http.expectOne(url + '/15/photo').flush(null, { status: 403, statusText: 'Forbidden' });
    navigation.fixture.detectChanges();
    const page = navigation.routeNativeElement!;
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('droits');
    expect(page.textContent).not.toContain('Septoriose');
    expect(creerUrl).not.toHaveBeenCalled();
  });
  async function ouvrirDetailAvecPhoto(diagnostic: DiagnosticResponse): Promise<HTMLElement> {
    const navigation = await ouvrirDetail(diagnostic.id);
    http.expectOne(url + '/' + diagnostic.id).flush(diagnostic);
    await navigation.fixture.whenStable();
    http.expectOne(url + '/' + diagnostic.id + '/photo').flush(photo);
    navigation.fixture.detectChanges();
    await navigation.fixture.whenStable();
    navigation.fixture.detectChanges();
    return navigation.routeNativeElement!;
  }

  function saisir(page: HTMLElement, selecteur: string, valeur: string): void {
    const champ = page.querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  }

  function choisir(page: HTMLElement, decision: string): void {
    page.querySelector<HTMLInputElement>('input[value="' + decision + '"]')!.click();
  }

  it('permet à l’agronome de corriger le résultat et affiche l’avis enregistré', async () => {
    roleConnecte = 'AGRONOME';
    const page = await ouvrirDetailAvecPhoto(demande);
    expect(page.textContent).not.toContain('En attente d’un avis agronomique');

    page.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await new Promise((fin) => setTimeout(fin));
    expect(page.textContent).toContain('Choisissez une décision');
    http.expectNone(url + '/15/avis');

    choisir(page, 'CORRIGE');
    await new Promise((fin) => setTimeout(fin));
    saisir(page, '#avis-categorie', '  Alternariose ');
    saisir(page, '#avis-commentaire', ' Anneaux concentriques. ');
    saisir(page, '#avis-recommandation', '   ');
    page.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await new Promise((fin) => setTimeout(fin));

    const requete = http.expectOne(url + '/15/avis');
    expect(requete.request.method).toBe('PUT');
    expect(requete.request.headers.get('Authorization')).toBe('Bearer jeton-de-test');
    expect(requete.request.body).toEqual({
      decision: 'CORRIGE',
      categorie: 'Alternariose',
      commentaire: 'Anneaux concentriques.',
      recommandation: null,
    });
    requete.flush({
      ...demande,
      decisionAvis: 'CORRIGE',
      categorieRetenue: 'Alternariose',
      commentaireAvis: 'Anneaux concentriques.',
      auteurAvisNom: 'Agronome',
      auteurAvisPrenom: 'Sami',
      dateAvis: '2026-11-28T09:00:00Z',
    });
    await new Promise((fin) => setTimeout(fin));
    expect(page.querySelector('form')).toBeNull();
    expect(page.textContent).toContain('Résultat corrigé');
    expect(page.textContent).toContain('Alternariose');
    expect(page.textContent).toContain('Septoriose');
    expect(page.textContent).toContain('Sami Agronome');
    expect(page.textContent).toContain('Aucune recommandation');
  });

  it('empêche de confirmer sans proposition et affiche le refus du serveur', async () => {
    roleConnecte = 'AGRONOME';
    const page = await ouvrirDetailAvecPhoto({
      ...demande,
      statutAnalyse: 'CULTURE_NON_COUVERTE',
      categoriePredite: null,
      score: null,
    });
    expect(page.querySelector<HTMLInputElement>('input[value="CONFIRME"]')!.disabled).toBe(true);

    choisir(page, 'INCERTAIN');
    await new Promise((fin) => setTimeout(fin));
    saisir(page, '#avis-commentaire', 'Photo floue.');
    page.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await new Promise((fin) => setTimeout(fin));
    const requete = http.expectOne(url + '/15/avis');
    expect(requete.request.body).toEqual({
      decision: 'INCERTAIN',
      categorie: null,
      commentaire: 'Photo floue.',
      recommandation: null,
    });
    requete.flush({}, { status: 409, statusText: 'Conflict' });
    await new Promise((fin) => setTimeout(fin));
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('déjà été donné');
  });

  it('montre l’avis à l’agriculteur sans formulaire', async () => {
    const page = await ouvrirDetailAvecPhoto({
      ...demande,
      decisionAvis: 'CONFIRME',
      categorieRetenue: 'Septoriose',
      commentaireAvis: 'Taches typiques.',
      recommandation: 'Retirer les feuilles atteintes.',
      auteurAvisNom: 'Agronome',
      auteurAvisPrenom: 'Sami',
      dateAvis: '2026-11-28T09:00:00Z',
    });
    expect(page.querySelector('form')).toBeNull();
    expect(page.textContent).toContain('Proposition confirmée');
    expect(page.textContent).toContain('Retirer les feuilles atteintes.');
    expect(page.textContent).not.toContain('En attente d’un avis agronomique');
  });
});

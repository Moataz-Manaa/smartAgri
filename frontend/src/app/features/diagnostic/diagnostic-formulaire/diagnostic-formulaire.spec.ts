import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { authInterceptor } from '../../../core/interceptors/auth-interceptor';
import { DiagnosticResponse } from '../../../core/models/diagnostic';
import { AuthService } from '../../../core/services/auth';
import { DiagnosticFormulaire } from './diagnostic-formulaire';

describe('Diagnostic par photo', () => {
  const url = 'http://localhost:8081/api/diagnostics';
  const reponse: DiagnosticResponse = {
    id: 15,
    plantationId: 9,
    dateDemande: '2026-11-27T10:00:00Z',
    auteurNom: 'Auteur',
    auteurPrenom: 'Test',
    statutAnalyse: 'MODELE_INDISPONIBLE',
    categoriePredite: null,
    score: null,
    versionModele: null,
    decisionAvis: null,
    categorieRetenue: null,
    commentaireAvis: null,
    recommandation: null,
    auteurAvisNom: null,
    auteurAvisPrenom: null,
    dateAvis: null,
  };
  const creerUrl = vi.fn(() => 'blob:apercu-photo');
  const revoquerUrl = vi.fn();
  let fixture: ComponentFixture<DiagnosticFormulaire>;
  let http: HttpTestingController;
  let page: HTMLElement;
  let champ: HTMLInputElement;
  let bouton: HTMLButtonElement;

  beforeEach(() => {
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
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { obtenirToken: async () => 'jeton-de-test' } },
      ],
    });

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DiagnosticFormulaire);
    fixture.componentRef.setInput('plantationId', 9);
    fixture.detectChanges();
    page = fixture.nativeElement;
    champ = page.querySelector<HTMLInputElement>('input[type="file"]')!;
    bouton = page.querySelector<HTMLButtonElement>('button[type="submit"]')!;
  });

  afterEach(() => {
    fixture.destroy();
    http.verify();
    vi.unstubAllGlobals();
  });

  function choisir(photo: File): void {
    Object.defineProperty(champ, 'files', { configurable: true, value: [photo] });
    champ.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function envoyer(): void {
    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    fixture.detectChanges();
  }

  it('affiche l’aperçu puis envoie une seule requête multipart authentifiée', async () => {
    const photo = new File(['image test'], 'feuille.jpg', { type: 'image/jpeg' });
    expect(bouton.disabled).toBe(true);
    choisir(photo);
    expect(page.querySelector('img')?.getAttribute('src')).toBe('blob:apercu-photo');
    expect(page.textContent).toContain('feuille.jpg');
    expect(bouton.disabled).toBe(false);

    envoyer();
    envoyer();
    expect(bouton.disabled).toBe(true);
    expect(champ.disabled).toBe(true);
    await fixture.whenStable();
    const requete = http.expectOne({ method: 'POST', url });
    const formulaire = requete.request.body as FormData;
    expect(formulaire.get('plantationId')).toBe('9');
    expect(formulaire.get('photo')).toBe(photo);
    expect(requete.request.headers.get('Authorization')).toBe('Bearer jeton-de-test');
    expect(requete.request.headers.has('Content-Type')).toBe(false);

    requete.flush(reponse, { status: 201, statusText: 'Created' });
    fixture.detectChanges();
    expect(page.querySelector('[role="status"]')?.textContent).toContain('Demande enregistrée');
    expect(page.querySelector('img')).toBeNull();
    expect(bouton.disabled).toBe(true);
    expect(revoquerUrl).toHaveBeenCalledWith('blob:apercu-photo');
  });

  it('refuse les fichiers vides, les autres formats et les photos au-delà de 5 Mo', () => {
    const fichiers: [File, string][] = [
      [new File([], 'vide.png', { type: 'image/png' }), 'Le fichier est vide'],
      [new File(['gif'], 'test.gif', { type: 'image/gif' }), 'JPEG ou PNG'],
      [
        new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'grande.png', { type: 'image/png' }),
        '5 Mo',
      ],
    ];
    for (const [photo, message] of fichiers) {
      choisir(photo);
      expect(page.querySelector('[role="alert"]')?.textContent).toContain(message);
      expect(page.querySelector('img')).toBeNull();
      expect(bouton.disabled).toBe(true);
      envoyer();
    }
    expect(creerUrl).not.toHaveBeenCalled();
    http.expectNone(url);
  });

  it('signale un aperçu illisible et libère son URL', () => {
    choisir(new File(['image corrompue'], 'feuille.png', { type: 'image/png' }));
    page.querySelector('img')!.dispatchEvent(new Event('error'));
    fixture.detectChanges();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('photo est illisible');
    expect(page.querySelector('img')).toBeNull();
    expect(bouton.disabled).toBe(true);
    expect(revoquerUrl).toHaveBeenCalledWith('blob:apercu-photo');
  });

  it('affiche le refus de l’API et conserve la photo sélectionnée', async () => {
    choisir(new File(['image test'], 'feuille.png', { type: 'image/png' }));
    envoyer();
    await fixture.whenStable();
    http.expectOne(url).flush({}, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('droits');
    expect(page.querySelector('img')).not.toBeNull();
    expect(bouton.disabled).toBe(false);
    page.querySelector<HTMLButtonElement>('button[type="button"]')!.click();
    fixture.detectChanges();
    expect(page.querySelector('img')).toBeNull();
    expect(bouton.disabled).toBe(true);
    expect(revoquerUrl).toHaveBeenCalledWith('blob:apercu-photo');
  });
});

import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  ViewChild,
  inject,
  signal,
} from '@angular/core';
import { DatePipe, DecimalPipe, DOCUMENT } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, map } from 'rxjs';
import { PlantationService } from '../../../core/services/plantation';
import { AuthService } from '../../../core/services/auth';
import { IrrigationService } from '../../../core/services/irrigation';
import { RecolteService } from '../../../core/services/recolte';
import { HistoriqueService } from '../../../core/services/historique';
import { PlantationResponse } from '../../../core/models/plantation';
import { StatutPlantationPipe } from '../../../shared/pipes/statut-plantation';
import { IconeActivite, TypeIcone } from '../../../shared/components/icone-activite/icone-activite';
import { APPARENCE_ACTIVITES } from '../../../shared/utils/activites';
import { ObservationListe } from '../../observation/observation-liste/observation-liste';
import { IrrigationListe } from '../../irrigation/irrigation-liste/irrigation-liste';
import { FertilisationListe } from '../../fertilisation/fertilisation-liste/fertilisation-liste';
import { TraitementListe } from '../../traitement/traitement-liste/traitement-liste';
import { RecolteListe } from '../../recolte/recolte-liste/recolte-liste';
import { HistoriqueListe } from '../../historique/historique-liste';
import { DiagnosticFormulaire } from '../../diagnostic/diagnostic-formulaire/diagnostic-formulaire';
import { DiagnosticListe } from '../../diagnostic/diagnostic-liste/diagnostic-liste';
import { ObservationFormulaire } from '../../observation/observation-formulaire/observation-formulaire';
import { IrrigationFormulaire } from '../../irrigation/irrigation-formulaire/irrigation-formulaire';
import { FertilisationFormulaire } from '../../fertilisation/fertilisation-formulaire/fertilisation-formulaire';
import { TraitementFormulaire } from '../../traitement/traitement-formulaire/traitement-formulaire';
import { RecolteFormulaire } from '../../recolte/recolte-formulaire/recolte-formulaire';

export type Onglet = 'journal' | 'diagnostics' | 'activites' | 'informations';

export interface ChiffresPlantation {
  eauMetresCubes: number;
  recolteKilogrammes: number;
  rendementKgParHectare: number | null;
  derniereActivite: string | null;
}

/** Activités saisies sur la plantation (la photo relève des diagnostics). */
export type ActiviteSuivie = Exclude<TypeIcone, 'PHOTO'>;

/** Ordre de la sous-navigation et nom utilisé dans l'adresse (`?activite=`). */
const ACTIVITES: { type: ActiviteSuivie; cle: string }[] = [
  { type: 'OBSERVATION', cle: 'observation' },
  { type: 'IRRIGATION', cle: 'irrigation' },
  { type: 'FERTILISATION', cle: 'fertilisation' },
  { type: 'TRAITEMENT', cle: 'traitement' },
  { type: 'RECOLTE', cle: 'recolte' },
];

/** Le libellé court remplace le libellé complet sur les petits écrans. */
const ONGLETS: { valeur: Onglet; libelle: string; libelleCourt: string }[] = [
  { valeur: 'journal', libelle: 'Journal', libelleCourt: 'Journal' },
  { valeur: 'diagnostics', libelle: 'Diagnostics', libelleCourt: 'Diagnostics' },
  { valeur: 'activites', libelle: 'Détail par activité', libelleCourt: 'Activités' },
  { valeur: 'informations', libelle: 'Informations', libelleCourt: 'Infos' },
];

@Component({
  selector: 'app-plantation-detail',
  imports: [
    RouterLink,
    DatePipe,
    DecimalPipe,
    StatutPlantationPipe,
    IconeActivite,
    ObservationListe,
    IrrigationListe,
    FertilisationListe,
    TraitementListe,
    RecolteListe,
    HistoriqueListe,
    DiagnosticFormulaire,
    DiagnosticListe,
    ObservationFormulaire,
    IrrigationFormulaire,
    FertilisationFormulaire,
    TraitementFormulaire,
    RecolteFormulaire,
  ],
  templateUrl: './plantation-detail.html',
  styleUrl: './plantation-detail.css',
  host: { '(document:keydown.escape)': 'fermerPanneau()' },
})
export class PlantationDetail implements OnInit {
  private service = inject(PlantationService);
  private irrigationService = inject(IrrigationService);
  private recolteService = inject(RecolteService);
  private historiqueService = inject(HistoriqueService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private document = inject(DOCUMENT);
  private destroyRef = inject(DestroyRef);
  authService = inject(AuthService);

  readonly onglets = ONGLETS;
  readonly actions: TypeIcone[] = [
    'OBSERVATION',
    'IRRIGATION',
    'FERTILISATION',
    'TRAITEMENT',
    'RECOLTE',
    'PHOTO',
  ];
  readonly apparence = APPARENCE_ACTIVITES;
  readonly activites = ACTIVITES;
  /** Titres des listes de l'onglet « Détail par activité ». */
  readonly pluriels: Record<ActiviteSuivie, string> = {
    OBSERVATION: 'Observations',
    IRRIGATION: 'Irrigations',
    FERTILISATION: 'Fertilisations',
    TRAITEMENT: 'Traitements',
    RECOLTE: 'Récoltes',
  };

  plantation = signal<PlantationResponse | null>(null);
  chargement = signal(true);
  erreur = signal('');
  onglet = signal<Onglet>('journal');
  chiffres = signal<ChiffresPlantation | null>(null);
  erreurChiffres = signal(false);
  /** Activité affichée dans l'onglet « Détail par activité ». */
  activite = signal<ActiviteSuivie>('OBSERVATION');
  /** Nombre d'entrées de chaque activité, affiché dans la sous-navigation. */
  compteurs = signal<Record<ActiviteSuivie, number> | null>(null);
  /** Incrémenté après un enregistrement pour recharger la liste affichée. */
  actualisation = signal(0);
  panneau = signal<TypeIcone | null>(null);
  /** Identifiant de l'activité modifiée dans le panneau ; null pour une nouvelle saisie. */
  activiteModifiee = signal<number | null>(null);
  confirmation = signal('');

  @ViewChild(HistoriqueListe) private journal?: HistoriqueListe;
  @ViewChild(DiagnosticListe) private diagnostics?: DiagnosticListe;
  @ViewChild('titrePanneau') private titrePanneau?: ElementRef<HTMLElement>;
  private declencheur: HTMLElement | null = null;

  constructor() {
    this.destroyRef.onDestroy(() => this.bloquerDefilement(false));
  }

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((parametres) => {
      const demande = parametres.get('onglet');
      this.onglet.set(ONGLETS.some((o) => o.valeur === demande) ? (demande as Onglet) : 'journal');
      const activite = ACTIVITES.find((a) => a.cle === parametres.get('activite'));
      this.activite.set(activite?.type ?? 'OBSERVATION');
    });

    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isSafeInteger(id) || id <= 0) {
      this.chargement.set(false);
      this.erreur.set('Identifiant invalide.');
      return;
    }
    this.service.consulterParId(id).subscribe({
      next: (plantation) => {
        this.plantation.set(plantation);
        this.chargement.set(false);
        this.chargerChiffres();
        this.chargerCompteurs();
      },
      error: () => {
        this.chargement.set(false);
        this.erreur.set(
          'Impossible de consulter cette plantation. Vérifiez votre accès et votre connexion.',
        );
      },
    });
  }

  /** L'agriculteur affecté saisit les activités tant que la campagne est ouverte. */
  peutSaisir(plantation: PlantationResponse): boolean {
    return this.authService.possedeRole('AGRICULTEUR') && !plantation.campagneCloturee;
  }

  choisirOnglet(onglet: Onglet): void {
    this.onglet.set(onglet);
    this.memoriserAdresse();
  }

  choisirActivite(type: ActiviteSuivie): void {
    this.onglet.set('activites');
    this.activite.set(type);
    this.memoriserAdresse();
  }

  /** L'onglet et l'activité sont gardés dans l'adresse : un retour ou un lien y ramène. */
  private memoriserAdresse(): void {
    const onglet = this.onglet();
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        onglet: onglet === 'journal' ? null : onglet,
        activite:
          onglet === 'activites' ? ACTIVITES.find((a) => a.type === this.activite())!.cle : null,
      },
      replaceUrl: true,
    });
  }

  /** Flèches gauche et droite pour passer d'un onglet à l'autre au clavier. */
  naviguerOnglets(evenement: KeyboardEvent): void {
    if (evenement.key !== 'ArrowRight' && evenement.key !== 'ArrowLeft') {
      return;
    }
    evenement.preventDefault();
    const position = ONGLETS.findIndex((o) => o.valeur === this.onglet());
    const pas = evenement.key === 'ArrowRight' ? 1 : -1;
    const suivant = ONGLETS[(position + pas + ONGLETS.length) % ONGLETS.length].valeur;
    this.choisirOnglet(suivant);
    this.document.getElementById('onglet-' + suivant)?.focus();
  }

  /** Ouvre le panneau de saisie, ou de modification lorsqu'un identifiant est donné. */
  ouvrirPanneau(type: TypeIcone, idActivite: number | null = null): void {
    // Le bouton cliqué a le focus : il le retrouvera à la fermeture du panneau.
    this.declencheur = this.document.activeElement as HTMLElement | null;
    this.confirmation.set('');
    this.activiteModifiee.set(idActivite);
    this.panneau.set(type);
    this.bloquerDefilement(true);
    // Le focus passe sur le titre du panneau pour les lecteurs d'écran et le clavier.
    setTimeout(() => this.titrePanneau?.nativeElement.focus());
  }

  /**
   * Ferme le panneau. Le focus revient sur le bouton d'origine, sauf après un
   * enregistrement : la liste se recharge et le message de confirmation le reçoit.
   */
  fermerPanneau(rendreFocus = true): void {
    if (this.panneau() === null) {
      return;
    }
    this.panneau.set(null);
    this.activiteModifiee.set(null);
    this.bloquerDefilement(false);
    // Le focus revient sur le bouton d'origine une fois la fiche réactivée (plus inerte).
    const declencheur = this.declencheur;
    this.declencheur = null;
    setTimeout(() =>
      rendreFocus ? declencheur?.focus() : this.document.getElementById('confirmation')?.focus(),
    );
  }

  /** Après un enregistrement : fermer, confirmer et montrer la nouvelle entrée. */
  apresEnregistrement(type: TypeIcone): void {
    const modification = this.activiteModifiee() !== null;
    this.fermerPanneau(false);
    if (type === 'PHOTO') {
      this.confirmation.set('Photo envoyée. L’agronome pourra examiner le diagnostic.');
      if (this.onglet() === 'diagnostics') {
        this.diagnostics?.charger(0);
      } else {
        this.choisirOnglet('diagnostics');
      }
      return;
    }
    const masculin = type === 'TRAITEMENT';
    const verbe = modification ? ' modifié' : ' enregistré';
    this.confirmation.set(this.apparence[type].libelle + verbe + (masculin ? '.' : 'e.'));
    this.chargerChiffres();
    this.chargerCompteurs();
    if (this.onglet() === 'activites') {
      // On reste sur la liste de l'activité saisie, rechargée.
      this.choisirActivite(type);
      this.actualisation.update((n) => n + 1);
    } else if (this.onglet() === 'journal') {
      this.journal?.charger(0);
    } else {
      this.choisirOnglet('journal');
    }
  }

  private chargerChiffres(): void {
    const plantation = this.plantation();
    if (plantation === null) {
      return;
    }
    this.erreurChiffres.set(false);
    forkJoin({
      eau: this.irrigationService.consulterTotal(plantation.id),
      recolte: this.recolteService.consulterTotal(plantation.id),
      derniere: this.historiqueService.consulterPage(plantation.id, 0, 1, '', '', ''),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ eau, recolte, derniere }) => {
          this.chiffres.set({
            eauMetresCubes: eau.volumeTotalMetresCubes,
            recolteKilogrammes: recolte.quantiteTotaleKilogrammes,
            rendementKgParHectare: recolte.rendementKgParHectare,
            derniereActivite: derniere.contenu[0]?.date ?? null,
          });
        },
        error: () => {
          this.chiffres.set(null);
          this.erreurChiffres.set(true);
        },
      });
  }

  private chargerCompteurs(): void {
    const plantation = this.plantation();
    if (plantation === null) {
      return;
    }
    const nombre = (type: ActiviteSuivie) =>
      this.historiqueService
        .consulterPage(plantation.id, 0, 1, type, '', '')
        .pipe(map((page) => page.totalElements));
    forkJoin({
      OBSERVATION: nombre('OBSERVATION'),
      IRRIGATION: nombre('IRRIGATION'),
      FERTILISATION: nombre('FERTILISATION'),
      TRAITEMENT: nombre('TRAITEMENT'),
      RECOLTE: nombre('RECOLTE'),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (compteurs) => this.compteurs.set(compteurs),
        // Sans compteurs, la sous-navigation reste utilisable.
        error: () => this.compteurs.set(null),
      });
  }

  private bloquerDefilement(actif: boolean): void {
    this.document.body?.classList.toggle('overflow-hidden', actif);
  }
}

import { Component, Input } from '@angular/core';

/** Types d'activité d'une plantation, plus l'envoi d'une photo de diagnostic. */
export type TypeIcone =
  'OBSERVATION' | 'IRRIGATION' | 'FERTILISATION' | 'TRAITEMENT' | 'RECOLTE' | 'PHOTO';

/**
 * Icône dessinée en SVG pour chaque type d'activité.
 * Décorative : le libellé est toujours écrit à côté.
 */
@Component({
  selector: 'app-icone-activite',
  template: `
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.8"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      class="h-full w-full"
    >
      @switch (type) {
        @case ('OBSERVATION') {
          <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z" />
          <circle cx="12" cy="12" r="3" />
        }
        @case ('IRRIGATION') {
          <path d="M12 3s6 6.4 6 11a6 6 0 0 1-12 0c0-4.6 6-11 6-11z" />
          <path d="M9.5 14.5a2.5 2.5 0 0 0 2.5 2.5" />
        }
        @case ('FERTILISATION') {
          <path d="M12 21v-9" />
          <path d="M12 12c0-4-3-6.5-7.5-6.5 0 4.2 3 6.5 7.5 6.5z" />
          <path d="M12 10c0-3.6 2.6-6 7-6 0 4-2.8 6-7 6z" />
        }
        @case ('TRAITEMENT') {
          <path d="M9 9h6v10.5a1.5 1.5 0 0 1-1.5 1.5h-3A1.5 1.5 0 0 1 9 19.5V9z" />
          <path d="M10 9V6h4v3" />
          <path d="M14 7h3.5" />
          <path d="M20 5v.01M20 8v.01M20 11v.01" />
        }
        @case ('RECOLTE') {
          <path d="M3.5 10h17l-1.6 8.4a2 2 0 0 1-2 1.6H7.1a2 2 0 0 1-2-1.6L3.5 10z" />
          <path d="M8 10l3-6M16 10l-3-6" />
          <path d="M9 14v2M12 14v2M15 14v2" />
        }
        @case ('PHOTO') {
          <path
            d="M4 8h3l1.8-2.5h6.4L17 8h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z"
          />
          <circle cx="12" cy="13" r="3.5" />
        }
      }
    </svg>
  `,
  host: { class: 'inline-block shrink-0' },
})
export class IconeActivite {
  @Input({ required: true }) type!: TypeIcone;
}

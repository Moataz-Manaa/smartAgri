import { Component } from '@angular/core';

/**
 * Crayon des boutons « Modifier ».
 * Décoratif : le bouton porte toujours son libellé dans aria-label et title.
 */
@Component({
  selector: 'app-icone-modifier',
  template: `
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      class="h-full w-full"
    >
      <path d="M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16v4z" />
      <path d="M13.5 6.5l4 4" />
    </svg>
  `,
  host: { class: 'inline-block h-4 w-4 shrink-0' },
})
export class IconeModifier {}

import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { CompteurNotificationsResponse, NotificationResponse } from '../models/notification';
import { PageResponse } from '../models/page';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);
  private apiUrl = 'http://localhost:8081/api/notifications';

  /** Nombre de notifications non lues, affiché sur la cloche de l'en-tête. */
  readonly nonLues = signal(0);

  consulterPage(page: number, taille: number): Observable<PageResponse<NotificationResponse>> {
    const params = new HttpParams().set('page', page).set('taille', taille);
    return this.http.get<PageResponse<NotificationResponse>>(this.apiUrl + '/pagination', {
      params,
    });
  }

  actualiserCompteur(): void {
    this.http.get<CompteurNotificationsResponse>(this.apiUrl + '/compteur').subscribe({
      next: (compteur) => this.nonLues.set(compteur.nonLues),
      // Un compteur indisponible ne doit pas gêner la navigation : la cloche garde sa valeur.
      error: () => undefined,
    });
  }

  marquerLue(id: number): Observable<void> {
    return this.http
      .put<void>(this.apiUrl + '/' + id + '/lecture', {})
      .pipe(tap(() => this.actualiserCompteur()));
  }

  marquerToutesLues(): Observable<void> {
    return this.http.put<void>(this.apiUrl + '/lecture', {}).pipe(tap(() => this.nonLues.set(0)));
  }
}

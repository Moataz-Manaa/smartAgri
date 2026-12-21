import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AvisDiagnosticRequest, DiagnosticResponse } from '../models/diagnostic';
import { PageResponse } from '../models/page';

@Injectable({ providedIn: 'root' })
export class DiagnosticService {
  private http = inject(HttpClient);
  private apiUrl = 'http://localhost:8081/api/diagnostics';

  creer(plantationId: number, photo: File): Observable<DiagnosticResponse> {
    const formulaire = new FormData();
    formulaire.append('plantationId', String(plantationId));
    formulaire.append('photo', photo);
    return this.http.post<DiagnosticResponse>(this.apiUrl, formulaire);
  }

  consulterPage(
    plantationId: number,
    page: number,
    taille: number,
  ): Observable<PageResponse<DiagnosticResponse>> {
    const params = new HttpParams()
      .set('plantationId', plantationId)
      .set('page', page)
      .set('taille', taille);
    return this.http.get<PageResponse<DiagnosticResponse>>(this.apiUrl + '/pagination', { params });
  }

  consulterParId(id: number): Observable<DiagnosticResponse> {
    return this.http.get<DiagnosticResponse>(this.apiUrl + '/' + id);
  }

  donnerAvis(id: number, avis: AvisDiagnosticRequest): Observable<DiagnosticResponse> {
    return this.http.put<DiagnosticResponse>(this.apiUrl + '/' + id + '/avis', avis);
  }

  consulterPhoto(id: number): Observable<Blob> {
    return this.http.get(this.apiUrl + '/' + id + '/photo', { responseType: 'blob' });
  }
}

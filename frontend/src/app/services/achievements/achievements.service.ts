// achievement.service.ts
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Achievement,UserAchievement } from '../../interfaces/achievements/Iachievement';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AchievementService {
  private http = inject(HttpClient);

  // ajuste para a URL base da sua API (ex.: `${environment.apiUrl}/achievement`)
  private readonly base = `${environment.apiUrl}/achievement`;

  /** Todas as conquistas existentes */
  getAll(): Observable<Achievement[]> {
    return this.http.get<Achievement[]>(this.base);
  }

  /** Conquistas do usuário logado (exige token) */
  getMine(): Observable<UserAchievement[]> {
    return this.http.get<UserAchievement[]>(`${this.base}/me`);
  }

  /** Conquistas de outro usuário; por padrão só as completadas */
  getByUser(userId: number, onlyCompleted = true): Observable<UserAchievement[]> {
    const params = new HttpParams().set('onlyCompleted', onlyCompleted);
    return this.http.get<UserAchievement[]>(`${this.base}/users/${userId}`, { params });
  }
}
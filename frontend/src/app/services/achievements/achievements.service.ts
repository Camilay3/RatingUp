import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Achievement,
  AchievementCategory,
  AchievementType,
  UserAchievement,
} from '../../interfaces/achievements/Iachievement';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AchievementService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/achievement`;

  /** Todas as conquistas disponíveis com filtros opcionais */
  getAll(category?: AchievementCategory, type?: AchievementType): Observable<Achievement[]> {
    let params = new HttpParams();
    if (category) {
      params = params.set('category', category);
    }
    if (type) {
      params = params.set('type', type);
    }
    return this.http.get<Achievement[]>(this.base, { params });
  }

  /** Conquistas do usuário logado com filtros opcionais */
  getMine(onlyCompleted?: boolean, category?: AchievementCategory): Observable<UserAchievement[]> {
    let params = new HttpParams();
    if (onlyCompleted !== undefined) {
      params = params.set('onlyCompleted', onlyCompleted);
    }
    if (category) {
      params = params.set('category', category);
    }
    return this.http.get<UserAchievement[]>(`${this.base}/me`, { params });
  }

  /** Conquistas de outro usuário; por padrão só as completadas */
  getByUser(
    userId: number,
    onlyCompleted = true,
    category?: AchievementCategory
  ): Observable<UserAchievement[]> {
    let params = new HttpParams().set('onlyCompleted', onlyCompleted);
    if (category) {
      params = params.set('category', category);
    }
    return this.http.get<UserAchievement[]>(`${this.base}/users/${userId}`, { params });
  }

  /** Títulos desbloqueados pelo usuário autenticado (sempre inclui "Iniciante") */
  getUnlockedTitles(): Observable<string[]> {
    return this.http.get<string[]>(`${this.base}/me/titles`);
  }

  /** Atualiza o título ativo exibido no perfil e nas partidas multiplayer */
  updateActiveTitle(title: string): Observable<unknown> {
    return this.http.patch(`${this.base}/me/title`, { title });
  }
}
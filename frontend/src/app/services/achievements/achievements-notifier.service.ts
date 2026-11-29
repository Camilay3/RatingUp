import { Injectable, inject, signal } from '@angular/core';
import { AchievementService } from './achievements.service';
import { Achievement,UserAchievement } from '../../interfaces/achievements/Iachievement';
import { firstValueFrom } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class AchievementNotifierService {
  private api = inject(AchievementService);

  /** Conquistas novas aguardando serem mostradas */
  readonly pending = signal<UserAchievement[]>([]);

  /** IDs já completados que o front conhece (null = ainda não inicializado) */
  private known: Set<number> | null = null;

  /** Registra o estado atual sem avisar nada. Chame após o login / ao abrir o app logado. */
  init() {
    this.api.getMine().subscribe({
      next: list => {
        this.known = new Set(list.filter(a => a.isCompleted).map(a => a.achievementId));
      },
      error: () => {},
    });
  }

  /** Chame ao fim de partida ou de fase: busca o /me e avisa só o que é novo */
  async checkNewUnlocks(): Promise<number> {
  try {
    const list = await firstValueFrom(this.api.getMine());
    const completed = list.filter(a => a.isCompleted);

    if (this.known === null) {
      this.known = new Set(completed.map(a => a.achievementId));
      return 0;
    }

    const fresh = completed.filter(a => !this.known!.has(a.achievementId));
    if (fresh.length) this.push(fresh);
    return fresh.length;
  } catch {
    return 0;
  }
}

  /** Use direto se o WebSocket enviar a conquista */
  push(items: UserAchievement[]) {
    this.pending.update(current => {
      const ids = new Set(current.map(a => a.achievementId));
      return [...current, ...items.filter(a => !ids.has(a.achievementId))];
    });
    items.forEach(a => this.known?.add(a.achievementId));
  }

  clear() {
    this.pending.set([]);
  }
}
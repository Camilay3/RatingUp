import { Injectable, computed, inject, signal } from '@angular/core';
import { AchievementService } from './achievements.service';
import { UserAchievement } from '../../interfaces/achievements/Iachievement';
import { firstValueFrom } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class AchievementNotifierService {
  private api = inject(AchievementService);

  readonly autoDismissMs = 5000;

  /** Conquistas novas aguardando serem mostradas em modais contextuais */
  readonly pending = signal<UserAchievement[]>([]);

  /** Fila FIFO de toasts globais animados */
  readonly toastQueue = signal<UserAchievement[]>([]);
  readonly activeToast = computed(() => this.toastQueue()[0] ?? null);
  readonly remainingToastCount = computed(() => Math.max(0, this.toastQueue().length - 1));

  /** IDs já completados que o front conhece (null = ainda não inicializado) */
  private known: Set<number> | null = null;
  private dismissTimer: ReturnType<typeof setTimeout> | null = null;
  private inFlightCheck: Promise<number> | null = null;

  isInitialized(): boolean {
    return this.known !== null;
  }

  /** Registra o estado atual sem avisar nada. Chame após o login / ao abrir o app logado. */
  init() {
    if (this.known !== null) {
      return;
    }
    this.api.getMine().subscribe({
      next: list => {
        this.known = new Set(list.filter(a => a.isCompleted).map(a => a.achievementId));
      },
      error: () => {
        /* silencia falha de inicialização para tentar novamente na próxima checagem */
      },
    });
  }

  /** Chame ao fim de atividade ou via interceptor HTTP: busca /me e enfileira só o que é novo */
  async checkNewUnlocks(): Promise<number> {
    if (this.inFlightCheck) {
      return this.inFlightCheck;
    }

    this.inFlightCheck = (async () => {
      try {
        const list = await firstValueFrom(this.api.getMine());
        const completed = list.filter(a => a.isCompleted);

        if (this.known === null) {
          this.known = new Set(completed.map(a => a.achievementId));
          return 0;
        }

        const fresh = completed.filter(a => !this.known!.has(a.achievementId));
        if (fresh.length) {
          this.push(fresh);
        }
        return fresh.length;
      } catch {
        return 0;
      } finally {
        this.inFlightCheck = null;
      }
    })();

    return this.inFlightCheck;
  }

  /** Enfileira conquistas para modal contextual e para a fila global de toasts */
  push(items: UserAchievement[]) {
    if (!items.length) {
      return;
    }

    this.pending.update(current => {
      const ids = new Set(current.map(a => a.achievementId));
      return [...current, ...items.filter(a => !ids.has(a.achievementId))];
    });

    this.toastQueue.update(queue => {
      const ids = new Set(queue.map(a => a.achievementId));
      return [...queue, ...items.filter(a => !ids.has(a.achievementId))];
    });

    items.forEach(a => this.known?.add(a.achievementId));

    if (this.activeToast() && !this.dismissTimer) {
      this.scheduleAutoDismiss();
    }
  }

  dismissCurrentToast() {
    this.cancelTimer();
    this.toastQueue.update(queue => queue.slice(1));
    if (this.activeToast()) {
      this.scheduleAutoDismiss();
    }
  }

  pauseAutoDismiss() {
    this.cancelTimer();
  }

  resumeAutoDismiss() {
    if (this.activeToast() && !this.dismissTimer) {
      this.scheduleAutoDismiss();
    }
  }

  clear() {
    this.pending.set([]);
  }

  clearToasts() {
    this.cancelTimer();
    this.toastQueue.set([]);
  }

  reset() {
    this.cancelTimer();
    this.pending.set([]);
    this.toastQueue.set([]);
    this.known = null;
  }

  private scheduleAutoDismiss() {
    this.cancelTimer();
    this.dismissTimer = setTimeout(() => {
      this.dismissTimer = null;
      this.dismissCurrentToast();
    }, this.autoDismissMs);
  }

  private cancelTimer() {
    if (this.dismissTimer) {
      clearTimeout(this.dismissTimer);
      this.dismissTimer = null;
    }
  }
}
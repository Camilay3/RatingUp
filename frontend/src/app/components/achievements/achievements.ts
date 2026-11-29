import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin } from 'rxjs';
import { AchievementService } from '../../services/achievements/achievements.service';
import { Achievement,UserAchievement,AchievementView } from '../../interfaces/achievements/Iachievement';

@Component({
  selector: 'app-achievements',
  imports: [DatePipe],
  templateUrl: './achievements.html',
  styleUrl: './achievements.scss',
})
export class Achievements {
  private service = inject(AchievementService);
  private destroyRef = inject(DestroyRef);

  /** Se não vier, carrega as conquistas do usuário logado (/me) */
  userId = input<number | null>(null);

  items = signal<AchievementView[]>([]);
  loading = signal(true);
  error = signal(false);

  completedCount = computed(() => this.items().filter(i => i.completed).length);
  total = computed(() => this.items().length);
  percent = computed(() =>
    this.total() ? Math.round((this.completedCount() / this.total()) * 100) : 0
  );

  constructor() {
    effect(() => this.load(this.userId()));
  }

  private load(userId: number | null) {
    this.loading.set(true);
    this.error.set(false);

    const mine$ = userId == null
      ? this.service.getMine()
      : this.service.getByUser(userId, false);

    forkJoin({ all: this.service.getAll(), mine: mine$ })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ all, mine }) => {
          const byId = new Map(mine.map(ua => [ua.achievement.id, ua]));

          const merged = all.map(a => {
            const ua = byId.get(a.id);
            return {
              ...a,
              completed: ua?.isCompleted ?? false,
              progress: ua?.progress,
              unlockedAt: ua?.unlockedAt,
            } as AchievementView;
          });

          merged.sort((a, b) => Number(b.completed) - Number(a.completed));

          this.items.set(merged);
          this.loading.set(false);
        },
        error: () => {
          this.error.set(true);
          this.loading.set(false);
        },
      });
  }
}
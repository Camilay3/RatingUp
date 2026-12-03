import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin } from 'rxjs';
import { AchievementService } from '../../services/achievements/achievements.service';
import {
  AchievementCategory,
  AchievementView,
} from '../../interfaces/achievements/Iachievement';

@Component({
  selector: 'app-achievements',
  imports: [DatePipe],
  templateUrl: './achievements.html',
  styleUrl: './achievements.scss',
})
export class Achievements {
  private service = inject(AchievementService);
  private destroyRef = inject(DestroyRef);

  readonly categories: ReadonlyArray<{ value: 'ALL' | AchievementCategory; label: string }> = [
    { value: 'ALL', label: 'Todas' },
    { value: 'THEORETICAL', label: 'Teórica' },
    { value: 'TACTICAL', label: 'Tática' },
    { value: 'CONSISTENCY', label: 'Consistência' },
  ];

  /** Se não vier, carrega as conquistas do usuário logado (/me) */
  userId = input<number | null>(null);

  items = signal<AchievementView[]>([]);
  loading = signal(true);
  error = signal(false);
  selectedCategory = signal<'ALL' | AchievementCategory>('ALL');

  completedCount = computed(() => this.items().filter(i => i.completed).length);
  total = computed(() => this.items().length);
  percent = computed(() =>
    this.total() ? Math.round((this.completedCount() / this.total()) * 100) : 0
  );
  totalXp = computed(() =>
    this.items()
      .filter(i => i.completed)
      .reduce((sum, i) => sum + i.rewardExperience, 0)
  );
  filteredItems = computed(() => {
    const cat = this.selectedCategory();
    return cat === 'ALL' ? this.items() : this.items().filter(i => i.category === cat);
  });

  constructor() {
    effect(() => this.load(this.userId()));
  }

  selectCategory(category: 'ALL' | AchievementCategory) {
    this.selectedCategory.set(category);
  }

  reload() {
    this.load(this.userId());
  }

  categoryLabel(category: AchievementCategory): string {
    switch (category) {
      case 'THEORETICAL':
        return 'Teórica';
      case 'TACTICAL':
        return 'Tática';
      case 'CONSISTENCY':
        return 'Consistência';
    }
  }

  categoryIcon(category: AchievementCategory): string {
    switch (category) {
      case 'THEORETICAL':
        return 'fa-book-open';
      case 'TACTICAL':
        return 'fa-chess-knight';
      case 'CONSISTENCY':
        return 'fa-trophy';
    }
  }

  private load(userId: number | null) {
    this.loading.set(true);
    this.error.set(false);

    const mine$ =
      userId == null ? this.service.getMine() : this.service.getByUser(userId, false);

    forkJoin({ all: this.service.getAll(), mine: mine$ })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ all, mine }) => {
          const byId = new Map(mine.map(ua => [ua.achievementId, ua]));

          const merged: AchievementView[] = all.map(a => {
            const ua = byId.get(a.id);
            const current = ua?.currentProgress ?? 0;
            const completed = ua?.isCompleted ?? false;
            const computedPercent = a.targetValue
              ? Math.min(100, Math.round((current / a.targetValue) * 100))
              : 0;
            return {
              ...a,
              completed,
              inProgress: !completed && current > 0 && a.targetValue > 1,
              currentProgress: current,
              completedAt: ua?.completedAt ?? null,
              percent:
                typeof ua?.progressPercentage === 'number'
                  ? ua.progressPercentage
                  : computedPercent,
            };
          });

          merged.sort((a, b) => {
            const completedDiff = Number(b.completed) - Number(a.completed);
            if (completedDiff !== 0) {
              return completedDiff;
            }
            const progressDiff = b.percent - a.percent;
            if (progressDiff !== 0) {
              return progressDiff;
            }
            return a.id - b.id;
          });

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
import { Component, OnDestroy, inject,output } from '@angular/core';
import { AchievementNotifierService } from '../../../../services/achievements/achievements-notifier.service';

@Component({
  selector: 'app-achievements-unlocked',
  imports: [],
  templateUrl: './achievements-unlocked.html',
  styleUrl: './achievements-unlocked.scss',
})
export class AchievementsUnlocked implements OnDestroy {
  notifier = inject(AchievementNotifierService);

  /** Emitido quando o usuário clica em "Continuar" */
  fechado = output<void>();

  fechar() {
    this.notifier.clear();
    this.fechado.emit();
  }

  ngOnDestroy() {
    this.notifier.clear();
  }
}
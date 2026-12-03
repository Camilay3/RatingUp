import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { AchievementCategory } from '../../../interfaces/achievements/Iachievement';
import { AchievementNotifierService } from '../../../services/achievements/achievements-notifier.service';

@Component({
  selector: 'app-achievement-toast',
  templateUrl: './achievement-toast.component.html',
  styleUrl: './achievement-toast.component.scss',
})
export class AchievementToastComponent {
  readonly notifier = inject(AchievementNotifierService);
  private readonly router = inject(Router);

  goToProfile() {
    this.notifier.dismissCurrentToast();
    void this.router.navigate(['/perfil'], { fragment: 'conquistas' });
  }

  close(event: Event) {
    event.stopPropagation();
    this.notifier.dismissCurrentToast();
  }

  onMouseEnter() {
    this.notifier.pauseAutoDismiss();
  }

  onMouseLeave() {
    this.notifier.resumeAutoDismiss();
  }

  iconClass(category?: AchievementCategory): string {
    switch (category) {
      case 'THEORETICAL':
        return 'fa-book-open';
      case 'TACTICAL':
        return 'fa-chess-knight';
      default:
        return 'fa-trophy';
    }
  }

  badgeVariant(category?: AchievementCategory): string {
    return category ?? 'CONSISTENCY';
  }
}

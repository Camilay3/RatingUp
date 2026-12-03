import { HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { tap } from 'rxjs';
import { AchievementNotifierService } from '../../services/achievements/achievements-notifier.service';

const TRACKED_POST_PATHS = [
  '/progresso/atualiza-fase',
  '/multiple-choice/session/quiz/answer',
  '/subtopic-practice',
];

function isTrackedGameAction(url: string): boolean {
  return (
    url.includes('/games/') &&
    (url.includes('/moves') || url.includes('/resign') || url.includes('/timeout'))
  );
}

export const achievementTrafficInterceptor: HttpInterceptorFn = (req, next) => {
  const notifier = inject(AchievementNotifierService);

  return next(req).pipe(
    tap(event => {
      if (!(event instanceof HttpResponse) || event.status < 200 || event.status >= 300) {
        return;
      }

      if (req.url.includes('/achievement')) {
        return;
      }

      if (req.method === 'GET' && req.url.includes('/conta/me')) {
        if (!notifier.isInitialized()) {
          notifier.init();
        }
        return;
      }

      if (req.method === 'DELETE' && req.url.includes('/auth/logout')) {
        notifier.reset();
        return;
      }

      if (
        req.method === 'POST' &&
        (TRACKED_POST_PATHS.some(path => req.url.includes(path)) || isTrackedGameAction(req.url))
      ) {
        void notifier.checkNewUnlocks();
      }
    })
  );
};

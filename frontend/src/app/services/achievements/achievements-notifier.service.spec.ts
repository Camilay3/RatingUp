import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AchievementNotifierService } from './achievements-notifier.service';
import { AchievementService } from './achievements.service';
import { UserAchievement } from '../../interfaces/achievements/Iachievement';

function ua(id: number, isCompleted: boolean): UserAchievement {
  return {
    achievementId: id,
    code: `CODE_${id}`,
    title: `Conquista ${id}`,
    description: 'Descrição',
    currentProgress: 0,
    targetValue: 1,
    isCompleted,
    completedAt: null,
  };
}

describe('AchievementNotifierService', () => {
  let service: AchievementNotifierService;
  let current: UserAchievement[];
  let falhar: boolean;

  beforeEach(() => {
    current = [];
    falhar = false;

    TestBed.configureTestingModule({
      providers: [
        {
          provide: AchievementService,
          useValue: {
            getMine: () => (falhar ? throwError(() => new Error('falhou')) : of(current)),
          },
        },
      ],
    });
    service = TestBed.inject(AchievementNotifierService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('na primeira consulta, sem init, só registra o estado e não avisa', async () => {
    current = [ua(1, true)];

    expect(await service.checkNewUnlocks()).toBe(0);
    expect(service.pending()).toEqual([]);
  });

  it('avisa só as conquistas novas depois do init', async () => {
    current = [ua(1, true), ua(2, false)];
    service.init();

    current = [ua(1, true), ua(2, true)];

    expect(await service.checkNewUnlocks()).toBe(1);
    expect(service.pending().map(a => a.achievementId)).toEqual([2]);
  });

  it('não repete uma conquista já avisada', async () => {
    service.init();
    current = [ua(1, true)];

    await service.checkNewUnlocks();
    expect(await service.checkNewUnlocks()).toBe(0);
    expect(service.pending().length).toBe(1);
  });

  it('push descarta duplicatas', () => {
    service.push([ua(1, true)]);
    service.push([ua(1, true), ua(2, true)]);

    expect(service.pending().map(a => a.achievementId)).toEqual([1, 2]);
  });

  it('clear esvazia a fila', () => {
    service.push([ua(1, true)]);
    service.clear();

    expect(service.pending()).toEqual([]);
  });

  it('devolve 0 se a API falhar', async () => {
    falhar = true;

    expect(await service.checkNewUnlocks()).toBe(0);
  });

  it('enfileira múltiplos toasts em FIFO e faz auto-dismiss sequencial', () => {
    jest.useFakeTimers();
    try {
      service.push([ua(1, true), ua(2, true)]);

      expect(service.activeToast()?.achievementId).toBe(1);
      expect(service.remainingToastCount()).toBe(1);

      jest.advanceTimersByTime(service.autoDismissMs);
      expect(service.activeToast()?.achievementId).toBe(2);
      expect(service.remainingToastCount()).toBe(0);

      jest.advanceTimersByTime(service.autoDismissMs);
      expect(service.activeToast()).toBeNull();
    } finally {
      jest.useRealTimers();
    }
  });

  it('pausa e retoma o auto-dismiss sem descartar o toast ativo', () => {
    jest.useFakeTimers();
    try {
      service.push([ua(1, true)]);
      service.pauseAutoDismiss();

      jest.advanceTimersByTime(service.autoDismissMs * 2);
      expect(service.activeToast()?.achievementId).toBe(1);

      service.resumeAutoDismiss();
      jest.advanceTimersByTime(service.autoDismissMs);
      expect(service.activeToast()).toBeNull();
    } finally {
      jest.useRealTimers();
    }
  });

  it('suporta init idempotente, deduplicação de checagem concorrente, clearToasts e reset', async () => {
    expect(service.isInitialized()).toBe(false);
    current = [ua(1, true)];
    service.init();
    expect(service.isInitialized()).toBe(true);

    // Nova chamada a init() não faz segunda consulta
    current = [ua(1, true), ua(2, true)];
    service.init();
    const p1 = service.checkNewUnlocks();
    const p2 = service.checkNewUnlocks();
    const [r1, r2] = await Promise.all([p1, p2]);
    expect(r1).toBe(1);
    expect(r2).toBe(1);

    service.push([]);
    expect(service.activeToast()?.achievementId).toBe(2);

    service.clearToasts();
    expect(service.toastQueue()).toEqual([]);

    service.push([ua(3, true)]);
    service.reset();
    expect(service.isInitialized()).toBe(false);
    expect(service.pending()).toEqual([]);
    expect(service.activeToast()).toBeNull();
  });
});
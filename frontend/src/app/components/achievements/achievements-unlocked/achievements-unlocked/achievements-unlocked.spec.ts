import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AchievementsUnlocked } from './achievements-unlocked';
import { AchievementNotifierService } from '../../../../services/achievements/achievements-notifier.service';
import { AchievementService } from '../../../../services/achievements/achievements.service';
import { UserAchievement } from '../../../../interfaces/achievements/Iachievement';

const conquista: UserAchievement = {
  achievementId: 1,
  code: 'FIRST_WIN',
  title: 'Primeira vitória',
  description: 'Vença sua primeira partida online.',
  currentProgress: 1,
  targetValue: 1,
  isCompleted: true,
  completedAt: null,
};

describe('AchievementsUnlocked', () => {
  let fixture: ComponentFixture<AchievementsUnlocked>;
  let notifier: AchievementNotifierService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AchievementsUnlocked],
      providers: [{ provide: AchievementService, useValue: { getMine: () => of([]) } }],
    }).compileComponents();

    fixture = TestBed.createComponent(AchievementsUnlocked);
    notifier = TestBed.inject(AchievementNotifierService);
  });

  it('não renderiza nada quando não há conquistas', () => {
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.unlocked')).toBeNull();
  });

  it('mostra o título das conquistas pendentes', () => {
    notifier.push([conquista]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Primeira vitória');
  });

  it('fechar limpa a fila e emite "fechado"', () => {
    notifier.push([conquista]);
    let emitido = false;
    fixture.componentInstance.fechado.subscribe(() => (emitido = true));

    fixture.componentInstance.fechar();

    expect(notifier.pending()).toEqual([]);
    expect(emitido).toBe(true);
  });
});
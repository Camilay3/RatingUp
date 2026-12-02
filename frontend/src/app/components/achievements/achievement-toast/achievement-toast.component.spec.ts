import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { AchievementToastComponent } from './achievement-toast.component';
import { AchievementNotifierService } from '../../../services/achievements/achievements-notifier.service';
import { AchievementService } from '../../../services/achievements/achievements.service';
import { UserAchievement } from '../../../interfaces/achievements/Iachievement';

function makeAchievement(
  id: number,
  category?: 'THEORETICAL' | 'TACTICAL' | 'CONSISTENCY'
): UserAchievement {
  return {
    achievementId: id,
    code: `CODE_${id}`,
    title: `Conquista ${id}`,
    description: `Descrição da conquista ${id}`,
    category,
    currentProgress: 1,
    targetValue: 1,
    isCompleted: true,
    completedAt: '2026-12-02T16:00:00',
    rewardExperience: 100,
    rewardTitle: null,
  };
}

describe('AchievementToastComponent', () => {
  let fixture: ComponentFixture<AchievementToastComponent>;
  let component: AchievementToastComponent;
  let notifier: AchievementNotifierService;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AchievementToastComponent],
      providers: [
        provideRouter([]),
        { provide: AchievementService, useValue: { getMine: () => of([]) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AchievementToastComponent);
    component = fixture.componentInstance;
    notifier = TestBed.inject(AchievementNotifierService);
    router = TestBed.inject(Router);
    jest.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    notifier.reset();
  });

  it('não exibe toast quando a fila está vazia', () => {
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.toast')).toBeNull();
  });

  it('exibe selo, nome, XP e contador de fila para múltiplas conquistas', () => {
    notifier.push([
      makeAchievement(1, 'THEORETICAL'),
      makeAchievement(2, 'TACTICAL'),
    ]);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Conquista 1');
    expect(text).toContain('+100 XP');
    expect(text).toContain('+1 na fila');
    expect(fixture.nativeElement.querySelector('.toast__badge--THEORETICAL')).toBeTruthy();
  });

  it('redireciona para a seção de conquistas no perfil ao clicar no toast', () => {
    notifier.push([makeAchievement(1, 'TACTICAL'), makeAchievement(2, 'CONSISTENCY')]);
    fixture.detectChanges();

    fixture.nativeElement.querySelector('.toast').click();

    expect(router.navigate).toHaveBeenCalledWith(['/perfil'], { fragment: 'conquistas' });
    expect(notifier.activeToast()?.achievementId).toBe(2);
  });

  it('fecha apenas o toast atual sem navegar quando clica no botão fechar', () => {
    notifier.push([makeAchievement(1, 'CONSISTENCY')]);
    fixture.detectChanges();

    fixture.nativeElement.querySelector('.toast__close').click();

    expect(router.navigate).not.toHaveBeenCalled();
    expect(notifier.activeToast()).toBeNull();
  });

  it('pausa e retoma auto-dismiss no hover e mapeia ícones por categoria', () => {
    const pauseSpy = jest.spyOn(notifier, 'pauseAutoDismiss');
    const resumeSpy = jest.spyOn(notifier, 'resumeAutoDismiss');

    notifier.push([makeAchievement(1)]);
    fixture.detectChanges();

    const toastEl = fixture.nativeElement.querySelector('.toast') as HTMLElement;
    toastEl.dispatchEvent(new Event('mouseenter'));
    toastEl.dispatchEvent(new Event('mouseleave'));

    expect(pauseSpy).toHaveBeenCalled();
    expect(resumeSpy).toHaveBeenCalled();
    expect(component.iconClass('THEORETICAL')).toBe('fa-book-open');
    expect(component.iconClass('TACTICAL')).toBe('fa-chess-knight');
    expect(component.iconClass('CONSISTENCY')).toBe('fa-trophy');
    expect(component.iconClass(undefined)).toBe('fa-trophy');
    expect(component.badgeVariant(undefined)).toBe('CONSISTENCY');
  });
});

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Achievements } from './achievements';
import { AchievementService } from '../../services/achievements/achievements.service';
import { Achievement, UserAchievement } from '../../interfaces/achievements/Iachievement';

const todas: Achievement[] = [
  {
    id: 1,
    code: 'FIRST_LOGIN',
    title: 'Primeiro Login',
    description: 'Realize seu primeiro acesso',
    category: 'CONSISTENCY',
    type: 'ONE_SHOT',
    targetValue: 1,
    rewardExperience: 25,
    rewardTitle: null,
  },
  {
    id: 2,
    code: 'COMPLETE_10_LESSONS',
    title: 'Enxadrista Focado',
    description: 'Conclua 10 lições do livro',
    category: 'THEORETICAL',
    type: 'INCREMENTAL',
    targetValue: 10,
    rewardExperience: 200,
    rewardTitle: 'Teórico',
  },
  {
    id: 3,
    code: 'TACTICAL_FORK',
    title: 'Ataque Duplo',
    description: 'Execute um garfo tático',
    category: 'TACTICAL',
    type: 'ONE_SHOT',
    targetValue: 1,
    rewardExperience: 150,
    rewardTitle: 'Tático',
  },
];

const minhas: UserAchievement[] = [
  {
    achievementId: 3,
    code: 'TACTICAL_FORK',
    title: 'Ataque Duplo',
    description: 'Execute um garfo tático',
    category: 'TACTICAL',
    type: 'ONE_SHOT',
    currentProgress: 1,
    targetValue: 1,
    progressPercentage: 100,
    isCompleted: true,
    completedAt: '2026-12-02T14:00:00',
    rewardExperience: 150,
    rewardTitle: 'Tático',
  },
  {
    achievementId: 2,
    code: 'COMPLETE_10_LESSONS',
    title: 'Enxadrista Focado',
    description: 'Conclua 10 lições do livro',
    category: 'THEORETICAL',
    type: 'INCREMENTAL',
    currentProgress: 4,
    targetValue: 10,
    isCompleted: false,
    completedAt: null,
  },
];

describe('Achievements', () => {
  let fixture: ComponentFixture<Achievements>;
  let component: Achievements;
  let mockService: {
    getAll: jest.Mock;
    getMine: jest.Mock;
    getByUser: jest.Mock;
  };

  beforeEach(async () => {
    mockService = {
      getAll: jest.fn(() => of(todas)),
      getMine: jest.fn(() => of(minhas)),
      getByUser: jest.fn(() => of(minhas)),
    };

    await TestBed.configureTestingModule({
      imports: [Achievements],
      providers: [{ provide: AchievementService, useValue: mockService }],
    }).compileComponents();

    fixture = TestBed.createComponent(Achievements);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('cruza catálogo com progresso do usuário e calcula totais e XP', () => {
    expect(component.total()).toBe(3);
    expect(component.completedCount()).toBe(1);
    expect(component.percent()).toBe(33);
    expect(component.totalXp()).toBe(150);
  });

  it('ordena desbloqueadas primeiro, depois parciais e por fim zeradas', () => {
    expect(component.items().map(i => i.id)).toEqual([3, 2, 1]);
    expect(component.items()[0].completed).toBe(true);
    expect(component.items()[1].inProgress).toBe(true);
    expect(component.items()[1].percent).toBe(40);
    expect(component.items()[2].completed).toBe(false);
    expect(component.items()[2].percent).toBe(0);
  });

  it('renderiza cards desbloqueados, esmaecidos e barra de progresso fracionada no DOM', () => {
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelectorAll('.card--unlocked').length).toBe(1);
    expect(el.querySelectorAll('.card--locked').length).toBe(2);
    expect(el.querySelectorAll('.card--partial').length).toBe(1);
    expect(el.querySelectorAll('.card__progress').length).toBe(1);
    expect(el.querySelector('.card__date')?.textContent).toContain('02/12/2026');
  });

  it('filtra por categoria e fornece rótulos e ícones corretos', () => {
    component.selectCategory('THEORETICAL');
    expect(component.filteredItems().length).toBe(1);
    expect(component.filteredItems()[0].code).toBe('COMPLETE_10_LESSONS');

    component.selectCategory('ALL');
    expect(component.filteredItems().length).toBe(3);

    expect(component.categoryLabel('THEORETICAL')).toBe('Teórica');
    expect(component.categoryLabel('TACTICAL')).toBe('Tática');
    expect(component.categoryLabel('CONSISTENCY')).toBe('Consistência');
    expect(component.categoryIcon('THEORETICAL')).toBe('fa-book-open');
    expect(component.categoryIcon('TACTICAL')).toBe('fa-chess-knight');
    expect(component.categoryIcon('CONSISTENCY')).toBe('fa-trophy');
  });

  it('carrega conquistas de outro usuário quando userId é informado', async () => {
    fixture.componentRef.setInput('userId', 42);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(mockService.getByUser).toHaveBeenCalledWith(42, false);
  });

  it('exibe estado de erro em falha HTTP e permite recarregar', async () => {
    mockService.getMine.mockReturnValueOnce(throwError(() => new Error('boom')));
    component.reload();
    fixture.detectChanges();

    expect(component.error()).toBe(true);
    expect(component.loading()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Não foi possível carregar as conquistas.');

    mockService.getMine.mockReturnValueOnce(of(minhas));
    component.reload();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(component.error()).toBe(false);
    expect(component.items().length).toBe(3);
  });

  it('trata targetValue zerado e lista vazia com segurança', async () => {
    mockService.getAll.mockReturnValueOnce(
      of([
        {
          id: 9,
          code: 'ZERO_TARGET',
          title: 'Zero',
          description: 'Meta zero',
          category: 'CONSISTENCY',
          targetValue: 0,
          rewardExperience: 0,
          rewardTitle: null,
        },
      ])
    );
    mockService.getMine.mockReturnValueOnce(of([]));
    component.reload();
    await fixture.whenStable();

    expect(component.items()[0].percent).toBe(0);

    mockService.getAll.mockReturnValueOnce(of([]));
    mockService.getMine.mockReturnValueOnce(of([]));
    component.reload();
    await fixture.whenStable();

    expect(component.percent()).toBe(0);
    expect(component.total()).toBe(0);
  });
});

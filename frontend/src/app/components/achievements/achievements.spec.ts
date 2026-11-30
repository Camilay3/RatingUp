import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Achievements } from './achievements';
import { AchievementService } from '../../services/achievements/achievements.service';
import { UserAchievement,Achievement } from '../../interfaces/achievements/Iachievement';

const todas: Achievement[] = [
  { id: 1, code: 'A_1', title: 'Conquista A', description: 'Descrição A', category: 'GAMES', targetValue: 1, rewardExperience: 10, rewardTitle: null },
  { id: 2, code: 'B_2', title: 'Conquista B', description: 'Descrição B', category: 'GAMES', targetValue: 4, rewardExperience: 20, rewardTitle: 'Mestre' },
];

const minhas: UserAchievement[] = [
  { achievementId: 2, code: 'B_2', title: 'Conquista B', description: 'Descrição B', currentProgress: 4, targetValue: 4, isCompleted: true, completedAt: null },
];

describe('Achievements', () => {
  let fixture: ComponentFixture<Achievements>;
  let component: Achievements;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Achievements],
      providers: [
        {
          provide: AchievementService,
          useValue: {
            getAll: () => of(todas),
            getMine: () => of(minhas),
            getByUser: () => of(minhas),
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Achievements);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('cruza todas as conquistas com as do usuário', () => {
    expect(component.total()).toBe(2);
    expect(component.completedCount()).toBe(1);
    expect(component.percent()).toBe(50);
  });

  it('coloca as desbloqueadas primeiro', () => {
    expect(component.items()[0].id).toBe(2);
    expect(component.items()[0].completed).toBe(true);
  });

  it('calcula o percentual de progresso das bloqueadas', () => {
    const bloqueada = component.items().find(i => i.id === 1)!;

    expect(bloqueada.completed).toBe(false);
    expect(bloqueada.percent).toBe(0);
  });
});
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { AchievementsUnlocked } from './achievements-unlocked';

describe('AchievementsUnlocked', () => {
  let component: AchievementsUnlocked;
  let fixture: ComponentFixture<AchievementsUnlocked>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AchievementsUnlocked]
    })
    .compileComponents();

    fixture = TestBed.createComponent(AchievementsUnlocked);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

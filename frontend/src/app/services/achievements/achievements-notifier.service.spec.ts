import { TestBed } from '@angular/core/testing';

import { AchievementsNotifierService } from './achievements-notifier.service';

describe('AchievementsNotifierService', () => {
  let service: AchievementsNotifierService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(AchievementsNotifierService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});

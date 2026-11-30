import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AchievementService } from './achievements.service';

describe('AchievementService', () => {
  let service: AchievementService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AchievementService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('getAll chama GET /achievement', () => {
    service.getAll().subscribe(list => expect(list.length).toBe(1));

    const req = http.expectOne('/achievement');
    expect(req.request.method).toBe('GET');
    req.flush([{ id: 1, title: 'Primeira vitória' }]);
  });

  it('getMine chama GET /achievement/me', () => {
    service.getMine().subscribe();

    const req = http.expectOne('/achievement/me');
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('getByUser envia o parâmetro onlyCompleted', () => {
    service.getByUser(5, false).subscribe();

    const req = http.expectOne(r => r.url === '/achievement/users/5');
    expect(req.request.params.get('onlyCompleted')).toBe('false');
    req.flush([]);
  });
});
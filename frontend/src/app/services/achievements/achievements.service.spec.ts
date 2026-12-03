import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AchievementService } from './achievements.service';

describe('AchievementsService', () => {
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

  it('getAll chama GET .../achievement', () => {
    service.getAll().subscribe(list => expect(list.length).toBe(1));

    const req = http.expectOne(r => r.url.endsWith('/achievement'));
    expect(req.request.method).toBe('GET');
    req.flush([{ id: 1, title: 'Primeira vitória' }]);
  });

  it('getMine chama GET .../achievement/me', () => {
    service.getMine().subscribe();

    const req = http.expectOne(r => r.url.endsWith('/achievement/me'));
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('getByUser chama .../achievement/users/{id} e envia onlyCompleted', () => {
    service.getByUser(5, false).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/achievement/users/5'));
    expect(req.request.params.get('onlyCompleted')).toBe('false');
    req.flush([]);
  });

  it('getByUser usa onlyCompleted=true por padrão', () => {
    service.getByUser(5).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/achievement/users/5'));
    expect(req.request.params.get('onlyCompleted')).toBe('true');
    req.flush([]);
  });

  it('envia filtros opcionais de categoria, tipo e onlyCompleted quando informados', () => {
    service.getAll('THEORETICAL', 'INCREMENTAL').subscribe();
    const reqAll = http.expectOne(r => r.url.endsWith('/achievement'));
    expect(reqAll.request.params.get('category')).toBe('THEORETICAL');
    expect(reqAll.request.params.get('type')).toBe('INCREMENTAL');
    reqAll.flush([]);

    service.getMine(true, 'CONSISTENCY').subscribe();
    const reqMine = http.expectOne(r => r.url.endsWith('/achievement/me'));
    expect(reqMine.request.params.get('onlyCompleted')).toBe('true');
    expect(reqMine.request.params.get('category')).toBe('CONSISTENCY');
    reqMine.flush([]);

    service.getByUser(8, false, 'TACTICAL').subscribe();
    const reqUser = http.expectOne(r => r.url.endsWith('/achievement/users/8'));
    expect(reqUser.request.params.get('onlyCompleted')).toBe('false');
    expect(reqUser.request.params.get('category')).toBe('TACTICAL');
    reqUser.flush([]);
  });

  it('getUnlockedTitles chama GET .../achievement/me/titles', () => {
    service.getUnlockedTitles().subscribe(titles => {
      expect(titles).toEqual(['Iniciante', 'Teórico']);
    });

    const req = http.expectOne(r => r.url.endsWith('/achievement/me/titles'));
    expect(req.request.method).toBe('GET');
    req.flush(['Iniciante', 'Teórico']);
  });

  it('updateActiveTitle envia PATCH .../achievement/me/title com o título escolhido', () => {
    service.updateActiveTitle('Teórico').subscribe();

    const req = http.expectOne(r => r.url.endsWith('/achievement/me/title'));
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ title: 'Teórico' });
    req.flush({ activeTitle: 'Teórico' });
  });
});
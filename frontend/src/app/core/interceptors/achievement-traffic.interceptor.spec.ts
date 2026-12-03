import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { achievementTrafficInterceptor } from './achievement-traffic.interceptor';
import { AchievementNotifierService } from '../../services/achievements/achievements-notifier.service';

describe('achievementTrafficInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let notifierMock: {
    isInitialized: jest.Mock;
    init: jest.Mock;
    checkNewUnlocks: jest.Mock;
    reset: jest.Mock;
  };

  beforeEach(() => {
    notifierMock = {
      isInitialized: jest.fn(() => false),
      init: jest.fn(),
      checkNewUnlocks: jest.fn().mockResolvedValue(0),
      reset: jest.fn(),
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([achievementTrafficInterceptor])),
        provideHttpClientTesting(),
        { provide: AchievementNotifierService, useValue: notifierMock },
      ],
    });

    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('inicializa o notifier ao carregar /conta/me quando ainda não inicializado', () => {
    http.get('/api/conta/me').subscribe();
    controller.expectOne('/api/conta/me').flush({ status: true });
    expect(notifierMock.init).toHaveBeenCalledTimes(1);

    notifierMock.isInitialized.mockReturnValue(true);
    http.get('/api/conta/me').subscribe();
    controller.expectOne('/api/conta/me').flush({ status: true });
    expect(notifierMock.init).toHaveBeenCalledTimes(1);
  });

  it('dispara checkNewUnlocks após atividades avaliáveis e reseta no logout', () => {
    const trackedUrls = [
      '/api/progresso/atualiza-fase',
      '/api/multiple-choice/session/quiz/answer',
      '/api/subtopic-practice/move',
      '/api/games/10/moves',
      '/api/games/10/resign',
      '/api/games/10/timeout',
    ];

    trackedUrls.forEach(url => {
      http.post(url, {}).subscribe();
      controller.expectOne(url).flush({});
    });

    expect(notifierMock.checkNewUnlocks).toHaveBeenCalledTimes(trackedUrls.length);

    http.delete('/api/auth/logout').subscribe();
    controller.expectOne('/api/auth/logout').flush({});
    expect(notifierMock.reset).toHaveBeenCalledTimes(1);
  });

  it('ignora chamadas de /achievement e GETs comuns', () => {
    http.get('/api/achievement/me').subscribe();
    controller.expectOne('/api/achievement/me').flush([]);

    http.get('/api/livro/paginas').subscribe();
    controller.expectOne('/api/livro/paginas').flush({});

    expect(notifierMock.checkNewUnlocks).not.toHaveBeenCalled();
    expect(notifierMock.init).not.toHaveBeenCalled();
  });
});

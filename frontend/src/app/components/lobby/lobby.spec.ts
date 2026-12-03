import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { GameService } from '../../services/game/game.service';
import { MatchmakingService } from '../../services/game/matchmaking.service';
import { RatingService } from '../../services/game/rating.service';
import { AuthService } from '../../services/user/auth.service';
import { Lobby } from './lobby';
import { TimeControlService } from '../../services/chess/time-control.service';
import {
	IMatchmakingNotification,
	MatchmakingConnectionState,
} from '../../interfaces/chess/IMatchmaking';

// Reaproveita a lógica real do RatingService, já que o serviço é mockado nos testes
class RatingServiceLogic extends RatingService {
	constructor() {
		super({} as any, new TimeControlService());
	}
}

describe('Lobby', () => {
	let gameService: Record<string, jest.Mock>;
	let matchmakingService: {
		joinQueue: jest.Mock;
		leaveQueue: jest.Mock;
		getStatus: jest.Mock;
		connect: jest.Mock;
		disconnect: jest.Mock;
		notifications$: Subject<IMatchmakingNotification>;
		connectionState$: BehaviorSubject<MatchmakingConnectionState>;
	};
	let notificationsSubject: Subject<IMatchmakingNotification>;
	let connectionStateSubject: BehaviorSubject<MatchmakingConnectionState>;
	let ratingService: {
		getMyRatings: jest.Mock;
		toRatingRows: jest.Mock;
		skillLabel: jest.Mock;
	};
	let authService: { getMyUser: any; me: jest.Mock; logout: jest.Mock };
	let snackBar: { open: jest.Mock };
	let navigate: jest.SpyInstance;
	let component: Lobby;

	const timeControl = new TimeControlService();
	const TIME_CONTROL_PRESETS = timeControl.presets;

	beforeEach(() => {
		notificationsSubject = new Subject<IMatchmakingNotification>();
		connectionStateSubject = new BehaviorSubject<MatchmakingConnectionState>('IDLE');

		gameService = {
			listOpen: jest.fn().mockResolvedValue([{
				gameId: 1, status: 'WAITING', myColor: null, opponentNickname: 'ana',
				initialTimeSeconds: 600, incrementSeconds: 0, timeControlCategory: 'RAPID',
			}]),
			listMine: jest.fn().mockResolvedValue([{
				gameId: 2, status: 'IN_PROGRESS', myColor: 'WHITE', opponentNickname: 'bob',
				initialTimeSeconds: 180, incrementSeconds: 2, timeControlCategory: 'BLITZ',
			}]),
			createGame: jest.fn().mockResolvedValue({ gameId: 7 }),
			joinGame: jest.fn().mockResolvedValue({ gameId: 1 }),
			cancelGame: jest.fn().mockResolvedValue(undefined),
			getHistory: jest.fn().mockResolvedValue({
				content: [{
					gameId: 30, opponentId: 2, opponentNickname: 'bob', myColor: 'WHITE', result: 'WHITE_WINS',
					endReason: 'CHECKMATE', timeControlCategory: 'BLITZ', initialTimeSeconds: 300, incrementSeconds: 0,
					myRatingBefore: 400, myRatingChange: 12, moveNumber: 20, startedAt: null, finishedAt: null,
				}],
				totalElements: 12, totalPages: 3, number: 0,
			}),
			getRanking: jest.fn().mockResolvedValue({
				content: [{
					rank: 1, userId: 9, nickname: 'Ada', avatarUrl: null, rating: 1500, gamesPlayed: 5,
					wins: 4, losses: 1, draws: 0, skillLevel: 'ADVANCED',
				}],
				totalElements: 1, totalPages: 1, number: 0,
			}),
		};

		matchmakingService = {
			joinQueue: jest.fn().mockResolvedValue({
				queueEntryId: 10,
				status: 'WAITING',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
				timeControlCategory: 'RAPID',
				rating: 400,
				matchedGameId: null,
				joinedAt: new Date().toISOString(),
			}),
			leaveQueue: jest.fn().mockResolvedValue(undefined),
			getStatus: jest.fn().mockResolvedValue(null),
			connect: jest.fn(),
			disconnect: jest.fn(),
			notifications$: notificationsSubject,
			connectionState$: connectionStateSubject,
		};

		const userSignal = signal({
			status: true,
			message: 'ok',
			data: { id: 9, nickname: 'Ada', name: 'Ada Lovelace', avatarUrl: '/avatars/ada.png' },
		});
		authService = {
			getMyUser: userSignal.asReadonly(),
			me: jest.fn().mockReturnValue(of(userSignal())),
			logout: jest.fn().mockReturnValue(of(undefined)),
		};

		ratingService = {
			getMyRatings: jest.fn().mockResolvedValue([{
				category: 'BLITZ', rating: 1300, gamesPlayed: 4, wins: 3, losses: 1, draws: 0,
				performanceRating: 1400, skillLevel: 'NOVICE',
			}]),
			toRatingRows: jest.fn((rows: any[]) => new RatingServiceLogic().toRatingRows(rows)),
			skillLabel: jest.fn((level: string) => new RatingServiceLogic().skillLabel(level as any)),
		};

		snackBar = { open: jest.fn() };

		TestBed.configureTestingModule({
			providers: [
				provideRouter([]),
				{ provide: GameService, useValue: gameService },
				{ provide: MatchmakingService, useValue: matchmakingService },
				{ provide: RatingService, useValue: ratingService },
				{ provide: AuthService, useValue: authService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		navigate = jest.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
		component = TestBed.createComponent(Lobby).componentInstance;
	});

	afterEach(() => jest.useRealTimers());

	it('loads games and ratings on init and refreshes games periodically until destroyed', () => {
		jest.useFakeTimers();
		const load = jest.spyOn(component, 'load').mockResolvedValue();
		const ratings = jest.spyOn(component, 'carregarRatings').mockResolvedValue();

		component.ngOnInit();
		expect(load).toHaveBeenCalledTimes(1);
		expect(ratings).toHaveBeenCalledTimes(1);

		jest.advanceTimersByTime(5000);
		expect(load).toHaveBeenCalledTimes(2);

		component.ngOnDestroy();
		jest.advanceTimersByTime(10000);
		expect(load).toHaveBeenCalledTimes(2);
		expect(ratings).toHaveBeenCalledTimes(1);
	});

	it('fills the open and own game lists', async () => {
		await component.load();

		expect(component.openGames).toHaveLength(1);
		expect(component.myGames).toHaveLength(1);
		expect(component.isLoading).toBe(false);
	});

	it('keeps going when loading fails', async () => {
		gameService['listOpen'].mockRejectedValue(new Error('offline'));

		await component.load();

		expect(component.openGames).toEqual([]);
		expect(component.isLoading).toBe(false);
	});

	describe('user rating summary', () => {
		it('builds one row per category and totals the games played', async () => {
			await component.carregarRatings();

			expect(component.ratingRows.map(r => r.category)).toEqual(['BULLET', 'BLITZ', 'RAPID', 'CLASSICAL']);
			expect(component.ratingRows[1]).toMatchObject({ rating: 1300, wins: 3 });
			expect(component.ratingRows[0].rating).toBeNull();
			expect(component.totalGames).toBe(4);
			expect(component.isLoadingRatings).toBe(false);
			expect(component.ratingsError).toBe(false);
		});

		it('flags an error and recovers on retry', async () => {
			ratingService.getMyRatings.mockRejectedValueOnce(new Error('offline'));

			await component.carregarRatings();
			expect(component.ratingsError).toBe(true);
			expect(component.isLoadingRatings).toBe(false);

			await component.carregarRatings();
			expect(component.ratingsError).toBe(false);
			expect(component.ratingRows).toHaveLength(4);
		});
	});

	describe('time control and increment', () => {
		it('starts on Rapid without increment', () => {
			expect(component.selectedControl.category).toBe('RAPID');
			expect(component.increment).toBe(0);
			expect(component.effectiveCategory).toBe('RAPID');
		});

		it('selects a preset', () => {
			component.selecionarControle(TIME_CONTROL_PRESETS[0]);

			expect(component.selectedControl.category).toBe('BULLET');
			expect(component.effectiveCategory).toBe('BULLET');
		});

		it('moves a preset to the category it will really be rated in when an increment is set', () => {
			component.selecionarControle(TIME_CONTROL_PRESETS[0]); // 1 min
			component.increment = 3; // 60 + 40*3 = 180s -> Blitz

			expect(component.effectiveCategory).toBe('BLITZ');
			expect(component.presetCategoryLabel(TIME_CONTROL_PRESETS[0])).toBe('Blitz');
			expect(component.presetCategoryLabel(TIME_CONTROL_PRESETS[3])).toBe('Clássico');
		});

		it('creates the game with the chosen time and increment', async () => {
			component.selecionarControle(TIME_CONTROL_PRESETS[1]);
			component.increment = 5;

			await component.criar();

			expect(gameService['createGame']).toHaveBeenCalledWith({
				initialTimeSeconds: 300,
				incrementSeconds: 5,
			});
		});
	});

	it('creates a game and navigates to it', async () => {
		await component.criar();

		expect(navigate).toHaveBeenCalledWith(['/partida', 7]);
		expect(component.isBusy).toBe(false);
	});

	it('joins a game and navigates to it', async () => {
		await component.entrar(1);

		expect(gameService['joinGame']).toHaveBeenCalledWith(1);
		expect(navigate).toHaveBeenCalledWith(['/partida', 1]);
	});

	it('cancels a game and reloads the lists', async () => {
		await component.cancelar(1);

		expect(gameService['cancelGame']).toHaveBeenCalledWith(1);
		expect(gameService['listOpen']).toHaveBeenCalled();
	});

	it('shows the server message when an action fails', async () => {
		gameService['createGame'].mockRejectedValue({ error: { message: 'Já existe partida' } });

		await component.criar();

		expect(snackBar.open).toHaveBeenCalledWith('Já existe partida', 'Fechar', { duration: 3000 });
		expect(gameService['listOpen']).toHaveBeenCalled();
		expect(component.isBusy).toBe(false);
	});

	it('shows a fallback message when the error has no body', async () => {
		gameService['joinGame'].mockRejectedValue(new Error('offline'));

		await component.entrar(1);

		expect(snackBar.open).toHaveBeenCalledWith('Erro ao entrar na partida', 'Fechar', { duration: 3000 });
	});

	it('ignores actions while another one is running', async () => {
		component.isBusy = true;

		await component.criar();

		expect(gameService['createGame']).not.toHaveBeenCalled();
	});

	it('renders the "Ritmo · ● tempo|acréscimo" buttons and the rating summary', async () => {
		const fixture = TestBed.createComponent(Lobby);
		fixture.detectChanges();
		// não usa whenStable(): o setInterval de 5s do lobby manteria a zona instável
		await new Promise(resolve => setTimeout(resolve));
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		const buttons = Array.from(el.querySelectorAll('.opcoes button'));
		expect(buttons).toHaveLength(4);
		expect(buttons[0].textContent).toContain('Bullet');
		expect(buttons[0].textContent).toContain('1|0');
		expect(el.querySelectorAll('app-ratings-panel .card')).toHaveLength(4);
		expect(el.querySelector('app-increment-selector')).not.toBeNull();
		expect(el.querySelectorAll('.atalho')).toHaveLength(0);

		// o resumo de desempenho mostra só o nome do tipo, sem tempo nem acréscimo
		const blitzRow = el.querySelectorAll('app-ratings-panel .card')[1];
		expect(blitzRow.querySelector('strong')?.textContent?.trim()).toBe('Blitz');
		expect(blitzRow.querySelector('app-time-control-badge')).toBeNull();
		expect(blitzRow.textContent).not.toContain('|');
		expect(blitzRow.textContent).toContain('Performance: 1400');

		fixture.destroy();
	});

	describe('history and ranking', () => {
		it('loads the history and the ranking on init', async () => {
			await component.carregarHistorico();
			await component.carregarRanking();

			expect(gameService['getHistory']).toHaveBeenCalledWith(null, 0);
			expect(gameService['getRanking']).toHaveBeenCalledWith('RAPID', 0);
			expect(component.history).toHaveLength(1);
			expect(component.historyTotalPages).toBe(3);
			expect(component.leaderboard[0].nickname).toBe('Ada');
			expect(component.isLoadingHistory).toBe(false);
			expect(component.isLoadingLeaderboard).toBe(false);
		});

		it('resets to the first page when the category changes', async () => {
			await component.mudarCategoriaHistorico('BLITZ');
			expect(gameService['getHistory']).toHaveBeenLastCalledWith('BLITZ', 0);

			await component.mudarCategoriaRanking('BULLET');
			expect(gameService['getRanking']).toHaveBeenLastCalledWith('BULLET', 0);

			await component.carregarHistorico(2);
			expect(gameService['getHistory']).toHaveBeenLastCalledWith('BLITZ', 2);
		});

		it('flags errors and recovers on retry', async () => {
			gameService['getHistory'].mockRejectedValueOnce(new Error('offline'));
			gameService['getRanking'].mockRejectedValueOnce(new Error('offline'));

			await component.carregarHistorico();
			await component.carregarRanking();
			expect(component.historyError).toBe(true);
			expect(component.leaderboardError).toBe(true);
			expect(component.isLoadingHistory).toBe(false);

			await component.carregarHistorico();
			await component.carregarRanking();
			expect(component.historyError).toBe(false);
			expect(component.leaderboardError).toBe(false);
		});

		it('renders both panels below the ratings', async () => {
			const fixture = TestBed.createComponent(Lobby);
			fixture.detectChanges();
			await new Promise(resolve => setTimeout(resolve));
			fixture.detectChanges();

			const el: HTMLElement = fixture.nativeElement;
			const sections = Array.from(el.querySelectorAll('.estatisticas'));
			expect(sections).toHaveLength(3);
			expect(sections[0].querySelector('app-ratings-panel')).not.toBeNull();
			expect(sections[1].querySelector('app-history-panel .card')).not.toBeNull();
			expect(sections[2].querySelector('app-leaderboard-panel .card')).not.toBeNull();
			fixture.destroy();
		});
	});

	describe('matchmaking queue flow', () => {
		it('starts searching, displays matched avatars on MATCH_FOUND, and redirects to game', async () => {
			jest.useFakeTimers();
			component.ngOnInit();
			await Promise.resolve();

			await component.buscarPartida();
			expect(matchmakingService.connect).toHaveBeenCalledWith(9);
			expect(matchmakingService.joinQueue).toHaveBeenCalledWith({
				initialTimeSeconds: 600,
				incrementSeconds: 0,
			});
			expect(component.matchmakingMode).toBe('SEARCHING');

			jest.advanceTimersByTime(2000);
			expect(component.searchElapsedSeconds).toBeGreaterThanOrEqual(2);

			notificationsSubject.next({
				type: 'MATCH_FOUND',
				queueEntryId: 10,
				gameId: 88,
				status: 'MATCHED',
				myColor: 'BLACK',
				opponentNickname: 'Tal',
				opponentAvatarUrl: '/avatars/tal.png',
				timeControlCategory: 'RAPID',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
			});

			expect(component.matchmakingMode).toBe('MATCHED');
			expect(component.matchedOpponentNickname).toBe('Tal');
			expect(component.matchedOpponentAvatarSrc).toContain('/avatars/tal.png');
			expect(component.matchedColor).toBe('BLACK');

			jest.advanceTimersByTime(1600);
			expect(matchmakingService.disconnect).toHaveBeenCalled();
			expect(navigate).toHaveBeenCalledWith(['/partida', 88]);
			component.ngOnDestroy();
		});

		it('cancels an active matchmaking search', async () => {
			await component.buscarPartida();
			expect(component.matchmakingMode).toBe('SEARCHING');

			await component.cancelarBusca();
			expect(matchmakingService.leaveQueue).toHaveBeenCalled();
			expect(matchmakingService.disconnect).toHaveBeenCalled();
			expect(component.matchmakingMode).toBe('IDLE');
		});

		it('shows expired state on QUEUE_EXPIRED notification', () => {
			component.ngOnInit();
			notificationsSubject.next({
				type: 'QUEUE_EXPIRED',
				queueEntryId: 10,
				gameId: null,
				status: 'EXPIRED',
				myColor: null,
				opponentNickname: null,
				opponentAvatarUrl: null,
				timeControlCategory: 'RAPID',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
			});

			expect(component.matchmakingMode).toBe('EXPIRED');
			expect(matchmakingService.disconnect).toHaveBeenCalled();
			component.ngOnDestroy();
		});

		it('handles connection error when joining queue', async () => {
			matchmakingService.joinQueue.mockRejectedValueOnce(new Error('network down'));

			await component.buscarPartida();

			expect(component.matchmakingMode).toBe('ERROR');
			expect(component.matchmakingError).toContain('conectar');
			expect(matchmakingService.disconnect).toHaveBeenCalled();
		});

		it('auto-starts matchmaking with query params from play again action', async () => {
			const route = TestBed.inject(ActivatedRoute);
			Object.defineProperty(route, 'snapshot', {
				value: {
					queryParamMap: convertToParamMap({ autoSearch: '1', initial: '300', increment: '2' }),
				},
				configurable: true,
			});
			const autoComponent = TestBed.createComponent(Lobby).componentInstance;

			autoComponent.ngOnInit();
			await Promise.resolve();
			await Promise.resolve();

			expect(autoComponent.selectedControl.initialSeconds).toBe(300);
			expect(autoComponent.increment).toBe(2);
			expect(matchmakingService.joinQueue).toHaveBeenCalledWith({
				initialTimeSeconds: 300,
				incrementSeconds: 2,
			});
			autoComponent.ngOnDestroy();
		});

		it('covers buscarPartida guards, immediate MATCHED/EXPIRED responses, and custom API errors', async () => {
			component.isBusy = true;
			await component.buscarPartida();
			expect(matchmakingService.joinQueue).not.toHaveBeenCalled();

			component.isBusy = false;
			matchmakingService.joinQueue.mockResolvedValueOnce({
				queueEntryId: 11,
				status: 'MATCHED',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
				timeControlCategory: 'RAPID',
				rating: 400,
				matchedGameId: 77,
				joinedAt: new Date().toISOString(),
			});
			await component.buscarPartida();
			expect(component.matchmakingMode).toBe('MATCHED');
			expect(component.matchedGameId).toBe(77);

			// Ignora nova busca enquanto está MATCHED
			await component.buscarPartida();
			expect(matchmakingService.joinQueue).toHaveBeenCalledTimes(1);

			component.fecharPainelMatchmaking();
			expect(component.matchmakingMode).toBe('IDLE');

			matchmakingService.joinQueue.mockResolvedValueOnce({
				queueEntryId: 12,
				status: 'EXPIRED',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
				timeControlCategory: 'RAPID',
				rating: 400,
				matchedGameId: null,
				joinedAt: new Date().toISOString(),
			});
			await component.buscarPartida();
			expect(component.matchmakingMode).toBe('EXPIRED');

			matchmakingService.joinQueue.mockRejectedValueOnce({ error: { message: 'Fila indisponível' } });
			await component.buscarPartida();
			expect(component.matchmakingMode).toBe('ERROR');
			expect(component.matchmakingError).toBe('Fila indisponível');
		});

		it('covers resolveCurrentUser fallback via authService.me(), cancelarBusca errors, and navigation guards', async () => {
			(authService as any).getMyUser = jest.fn().mockReturnValue(null);
			(authService as any).me = jest.fn().mockReturnValueOnce(
				of({
					status: true,
					message: 'ok',
					data: { id: 15, nickname: '', name: 'Carlos', avatarUrl: 'https://cdn.example/c.png' },
				})
			);

			const id = await (component as any).resolveCurrentUser();
			expect(id).toBe(15);
			expect(component.myNickname).toBe('Carlos');
			expect(component.myAvatarSrc).toBe('https://cdn.example/c.png');

			(authService as any).me = jest.fn().mockReturnValueOnce(throwError(() => new Error('offline')));
			const sameId = await (component as any).resolveCurrentUser();
			expect(sameId).toBe(15);

			// cancelarBusca guard & error toast
			component.isCancellingSearch = true;
			await component.cancelarBusca();
			expect(matchmakingService.leaveQueue).not.toHaveBeenCalled();

			component.isCancellingSearch = false;
			matchmakingService.leaveQueue.mockRejectedValueOnce({ error: { message: 'Sem sessão' } });
			await component.cancelarBusca();
			expect(snackBar.open).toHaveBeenCalledWith('Sem sessão', 'Fechar', { duration: 3000 });
			expect(component.matchmakingMode).toBe('IDLE');

			// irParaPartidaAgora sem e com matchedGameId
			component.matchedGameId = null;
			component.irParaPartidaAgora();
			expect(navigate).not.toHaveBeenCalled();

			component.matchedGameId = 91;
			component.irParaPartidaAgora();
			expect(navigate).toHaveBeenCalledWith(['/partida', 91]);
		});

		it('covers inicializarMatchmaking statuses and duplicate MATCH_FOUND / QUEUE_EXPIRED notifications', async () => {
			jest.useFakeTimers();
			component.ngOnInit();
			await Promise.resolve();
			await Promise.resolve();

			matchmakingService.getStatus.mockResolvedValueOnce({
				queueEntryId: 20,
				status: 'WAITING',
				initialTimeSeconds: 600,
				incrementSeconds: 0,
				timeControlCategory: 'RAPID',
				rating: 400,
				matchedGameId: null,
				joinedAt: 'invalid-date',
			});
			await (component as any).inicializarMatchmaking();
			expect(component.matchmakingMode).toBe('SEARCHING');
			expect(component.searchElapsedSeconds).toBe(0);
			jest.advanceTimersByTime(2000);
			expect(component.searchElapsedSeconds).toBe(2);

			// Notificação sem gameId não altera modo
			notificationsSubject.next({ type: 'MATCH_FOUND', gameId: null });
			expect(component.matchmakingMode).toBe('SEARCHING');

			// MATCH_FOUND completo seguido de MATCH_FOUND repetido para o mesmo gameId
			notificationsSubject.next({
				type: 'MATCH_FOUND',
				gameId: 55,
				opponentNickname: 'Tal',
				opponentAvatarUrl: '/avatars/tal.png',
				myColor: 'BLACK',
			});
			expect(component.matchmakingMode).toBe('MATCHED');
			expect(component.matchedOpponentNickname).toBe('Tal');
			expect(component.matchedColor).toBe('BLACK');

			notificationsSubject.next({ type: 'MATCH_FOUND', gameId: 55 });
			expect(component.matchedOpponentNickname).toBe('Tal');

			notificationsSubject.next({
				type: 'MATCH_FOUND',
				gameId: 56,
				opponentAvatarUrl: null,
			});
			expect(component.matchedOpponentAvatarSrc).toBe('/userDefault.webp');

			// QUEUE_EXPIRED via notificação
			notificationsSubject.next({ type: 'QUEUE_EXPIRED' });
			expect(component.matchmakingMode).toBe('EXPIRED');

			// inicializarMatchmaking para MATCHED, EXPIRED e erro silencioso
			matchmakingService.getStatus.mockResolvedValueOnce({
				queueEntryId: 21,
				status: 'MATCHED',
				matchedGameId: 88,
			});
			await (component as any).inicializarMatchmaking();
			expect(component.matchedGameId).toBe(88);

			matchmakingService.getStatus.mockResolvedValueOnce({
				queueEntryId: 22,
				status: 'EXPIRED',
				matchedGameId: null,
			});
			await (component as any).inicializarMatchmaking();
			expect(component.matchmakingMode).toBe('EXPIRED');

			matchmakingService.getStatus.mockRejectedValueOnce(new Error('timeout'));
			await expect((component as any).inicializarMatchmaking()).resolves.toBeUndefined();

			component.ngOnDestroy();
		});

		it('desconecta matchmaking e redireciona ao fazer logout no lobby', () => {
			const navigateByUrlSpy = jest.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

			component.sair();
			expect(matchmakingService.disconnect).toHaveBeenCalled();
			expect(navigateByUrlSpy).toHaveBeenCalledWith('/acesso');

			authService.logout.mockReturnValueOnce(throwError(() => ({ error: {} })));
			component.sair();
			expect(snackBar.open).toHaveBeenCalledWith('Erro ao sair da conta', 'Fechar', { duration: 3000 });
		});
	});
});

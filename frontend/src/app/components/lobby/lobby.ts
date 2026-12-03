import { ChangeDetectorRef, Component, inject, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar';
import { firstValueFrom, Subscription } from 'rxjs';
import { environment } from '../../../environments/environment';
import { GameService } from '../../services/game/game.service';
import { MatchmakingService } from '../../services/game/matchmaking.service';
import { RatingService } from '../../services/game/rating.service';
import { AuthService } from '../../services/user/auth.service';
import { IGameSummary } from '../../interfaces/chess/IGameSummary';
import { IGameHistoryItem, ILeaderboardEntry } from '../../interfaces/chess/IGameHistory';
import {
	IMatchmakingNotification,
	IMatchmakingQueueResponse,
	MatchmakingConnectionState,
} from '../../interfaces/chess/IMatchmaking';
import { IRatingRow } from '../../interfaces/chess/IRatingRow';
import { ITimeControlPreset, TimeControlCategory } from '../../interfaces/chess/ITimeControl';
import { TimeControlService } from '../../services/chess/time-control.service';
import { TimeControlBadgeComponent } from '../time-control-badge/time-control-badge.component';
import { IncrementSelectorComponent } from '../increment-selector/increment-selector.component';
import { RatingsPanelComponent } from '../ratings-panel/ratings-panel.component';
import { HistoryPanelComponent } from '../history-panel/history-panel.component';
import { LeaderboardPanelComponent } from '../leaderboard-panel/leaderboard-panel.component';
import { MatchmakingPanelComponent } from '../matchmaking-panel/matchmaking-panel.component';

@Component({
	selector: 'app-lobby',
	standalone: true,
	imports: [
		RouterLink,
		TimeControlBadgeComponent,
		IncrementSelectorComponent,
		RatingsPanelComponent,
		HistoryPanelComponent,
		LeaderboardPanelComponent,
		MatchmakingPanelComponent,
	],
	templateUrl: './lobby.html',
	styleUrl: './lobby.scss',
})
export class Lobby implements OnInit, OnDestroy {
	private readonly gameService = inject(GameService);
	private readonly matchmakingService = inject(MatchmakingService);
	private readonly ratingService = inject(RatingService);
	private readonly authService = inject(AuthService);
	private readonly timeControlService = inject(TimeControlService);
	private readonly route = inject(ActivatedRoute, { optional: true });
	private readonly router = inject(Router);
	private readonly snackBar = inject(MatSnackBar);
	private readonly cdr = inject(ChangeDetectorRef);

	readonly timeControls = this.timeControlService.presets;

	selectedControl: ITimeControlPreset = this.timeControlService.defaultPreset;
	// segundos de acréscimo por jogada (0 = sem acréscimo)
	increment = this.timeControlService.defaultPreset.incrementSeconds;

	openGames: IGameSummary[] = [];
	myGames: IGameSummary[] = [];
	isLoading = true;
	isBusy = false;

	ratingRows: IRatingRow[] = [];
	isLoadingRatings = true;
	ratingsError = false;

	// estado da busca automática (matchmaking)
	matchmakingMode: 'IDLE' | 'SEARCHING' | 'MATCHED' | 'EXPIRED' | 'ERROR' = 'IDLE';
	connectionState: MatchmakingConnectionState = 'IDLE';
	searchElapsedSeconds = 0;
	isCancellingSearch = false;
	matchmakingError = '';
	matchedGameId: number | null = null;
	matchedColor: 'WHITE' | 'BLACK' | null = null;
	matchedOpponentNickname = 'Adversário';
	matchedOpponentAvatarSrc = '/userDefault.webp';
	myNickname = 'Você';
	myAvatarSrc = '/userDefault.webp';
	myUserId: number | null = null;

	// histórico de partidas e ranking
	history: IGameHistoryItem[] = [];
	historyPage = 0;
	historyTotalPages = 0;
	historyCategory: TimeControlCategory | null = null;
	isLoadingHistory = true;
	historyError = false;

	leaderboard: ILeaderboardEntry[] = [];
	leaderboardPage = 0;
	leaderboardTotalPages = 0;
	leaderboardCategory: TimeControlCategory = 'RAPID';
	isLoadingLeaderboard = true;
	leaderboardError = false;

	private refreshTimer?: ReturnType<typeof setInterval>;
	private searchClockTimer?: ReturnType<typeof setInterval>;
	private redirectTimer?: ReturnType<typeof setTimeout>;
	private readonly subscriptions = new Subscription();

	get effectiveCategory(): TimeControlCategory {
		return this.timeControlService.estimateCategory(this.selectedControl.initialSeconds, this.increment);
	}

	get totalGames(): number {
		return this.ratingRows.reduce((sum, r) => sum + r.gamesPlayed, 0);
	}

	ngOnInit() {
		this.load();
		this.carregarRatings();
		this.carregarHistorico();
		this.carregarRanking();
		this.refreshTimer = setInterval(() => this.load(), 5000);

		this.subscriptions.add(
			this.matchmakingService.notifications$.subscribe((notification) =>
				this.handleNotification(notification)
			)
		);
		this.subscriptions.add(
			this.matchmakingService.connectionState$.subscribe((state) => {
				this.connectionState = state;
				this.cdr.detectChanges();
			})
		);

		const params = this.route?.snapshot?.queryParamMap;
		if (params?.get('autoSearch') === '1') {
			const initial = Number(params.get('initial'));
			const inc = Number(params.get('increment'));
			const preset = this.timeControls.find((p) => p.initialSeconds === initial);
			if (preset) {
				this.selectedControl = preset;
			}
			if (!Number.isNaN(inc) && inc >= 0) {
				this.increment = inc;
			}
			void this.router.navigate([], { replaceUrl: true });
			void this.buscarPartida();
			return;
		}

		void this.inicializarMatchmaking();
	}

	ngOnDestroy() {
		clearInterval(this.refreshTimer);
		this.stopSearchClock();
		clearTimeout(this.redirectTimer);
		this.subscriptions.unsubscribe();
		this.matchmakingService.disconnect();
	}

	selecionarControle(preset: ITimeControlPreset) {
		this.selectedControl = preset;
	}

	categoryLabel(category?: string | null): string {
		return this.timeControlService.categoryLabel(category);
	}

	presetCategoryLabel(preset: ITimeControlPreset): string {
		return this.timeControlService.categoryLabel(
			this.timeControlService.estimateCategory(preset.initialSeconds, this.increment),
		);
	}

	async load() {
		try {
			const [open, mine] = await Promise.all([
				this.gameService.listOpen(),
				this.gameService.listMine(),
			]);
			this.openGames = open;
			this.myGames = mine;
		} catch {
		}
		this.isLoading = false;
		this.cdr.detectChanges();
	}

	async carregarRatings() {
		this.isLoadingRatings = true;
		this.ratingsError = false;
		try {
			this.ratingRows = this.ratingService.toRatingRows(await this.ratingService.getMyRatings());
		} catch {
			this.ratingsError = true;
		}
		this.isLoadingRatings = false;
		this.cdr.detectChanges();
	}

	async carregarHistorico(page = this.historyPage) {
		this.isLoadingHistory = true;
		this.historyError = false;
		try {
			const result = await this.gameService.getHistory(this.historyCategory, page);
			this.history = result.content;
			this.historyPage = result.number;
			this.historyTotalPages = result.totalPages;
		} catch {
			this.historyError = true;
		}
		this.isLoadingHistory = false;
		this.cdr.detectChanges();
	}

	mudarCategoriaHistorico(category: TimeControlCategory | null) {
		this.historyCategory = category;
		return this.carregarHistorico(0);
	}

	async carregarRanking(page = this.leaderboardPage) {
		this.isLoadingLeaderboard = true;
		this.leaderboardError = false;
		try {
			const result = await this.gameService.getRanking(this.leaderboardCategory, page);
			this.leaderboard = result.content;
			this.leaderboardPage = result.number;
			this.leaderboardTotalPages = result.totalPages;
		} catch {
			this.leaderboardError = true;
		}
		this.isLoadingLeaderboard = false;
		this.cdr.detectChanges();
	}

	mudarCategoriaRanking(category: TimeControlCategory) {
		this.leaderboardCategory = category;
		return this.carregarRanking(0);
	}

	async criar() {
		await this.run(async () => {
			const game = await this.gameService.createGame({
				initialTimeSeconds: this.selectedControl.initialSeconds,
				incrementSeconds: this.increment,
			});
			await this.router.navigate(['/partida', game.gameId]);
		}, 'Erro ao criar a partida');
	}

	async entrar(gameId: number) {
		await this.run(async () => {
			const game = await this.gameService.joinGame(gameId);
			await this.router.navigate(['/partida', game.gameId]);
		}, 'Erro ao entrar na partida');
	}

	async cancelar(gameId: number) {
		await this.run(async () => {
			await this.gameService.cancelGame(gameId);
			await this.load();
		}, 'Erro ao cancelar a partida');
	}

	async buscarPartida() {
		if (this.isBusy || this.matchmakingMode === 'SEARCHING' || this.matchmakingMode === 'MATCHED') {
			return;
		}

		this.isBusy = true;
		this.matchmakingError = '';
		this.matchedGameId = null;
		this.matchedColor = null;
		this.matchedOpponentNickname = 'Adversário';
		this.matchedOpponentAvatarSrc = '/userDefault.webp';
		this.cdr.detectChanges();

		try {
			const userId = await this.resolveCurrentUser();
			if (userId != null) {
				this.matchmakingService.connect(userId);
			}

			const queue = await this.matchmakingService.joinQueue({
				initialTimeSeconds: this.selectedControl.initialSeconds,
				incrementSeconds: this.increment,
			});

			if (queue.status === 'MATCHED' && queue.matchedGameId) {
				this.onMatchFound(queue.matchedGameId);
			} else if (queue.status === 'EXPIRED') {
				this.handleQueueExpired();
			} else {
				this.startSearchingFrom(queue);
			}
		} catch (e: any) {
			this.stopSearchClock();
			this.matchmakingService.disconnect();
			this.matchmakingError =
				e?.error?.message ??
				'Não foi possível conectar ao servidor de matchmaking. Verifique sua conexão e tente novamente.';
			this.matchmakingMode = 'ERROR';
		} finally {
			this.isBusy = false;
			this.cdr.detectChanges();
		}
	}

	async cancelarBusca() {
		if (this.isCancellingSearch) return;
		this.isCancellingSearch = true;
		this.cdr.detectChanges();

		try {
			await this.matchmakingService.leaveQueue();
		} catch (e: any) {
			this.snackBar.open(e?.error?.message ?? 'Busca encerrada', 'Fechar', { duration: 3000 });
		} finally {
			this.isCancellingSearch = false;
			this.stopSearchClock();
			this.matchmakingService.disconnect();
			this.matchmakingMode = 'IDLE';
			this.cdr.detectChanges();
		}
	}

	irParaPartidaAgora() {
		if (!this.matchedGameId) return;
		const targetId = this.matchedGameId;
		clearTimeout(this.redirectTimer);
		this.redirectTimer = undefined;
		this.matchmakingService.disconnect();
		void this.router.navigate(['/partida', targetId]);
	}

	fecharPainelMatchmaking() {
		this.stopSearchClock();
		clearTimeout(this.redirectTimer);
		this.redirectTimer = undefined;
		this.matchmakingService.disconnect();
		this.matchmakingMode = 'IDLE';
		this.matchmakingError = '';
		this.cdr.detectChanges();
	}

	private async inicializarMatchmaking() {
		const userId = await this.resolveCurrentUser();
		try {
			const status = await this.matchmakingService.getStatus();
			if (!status) return;

			if (status.status === 'WAITING') {
				if (userId != null) this.matchmakingService.connect(userId);
				this.startSearchingFrom(status);
			} else if (status.status === 'MATCHED' && status.matchedGameId) {
				this.onMatchFound(status.matchedGameId);
			} else if (status.status === 'EXPIRED') {
				this.handleQueueExpired();
			}
		} catch {
			// falha silenciosa na checagem inicial
		}
	}

	private async resolveCurrentUser(): Promise<number | null> {
		let user = this.authService.getMyUser()?.data;
		if (!user) {
			try {
				user = (await firstValueFrom(this.authService.me()))?.data;
			} catch {
				return this.myUserId;
			}
		}
		if (user) {
			this.myUserId = user.id;
			this.myNickname = user.nickname || user.name || 'Você';
			this.myAvatarSrc = this.resolveAvatarUrl(user.avatarUrl);
			this.cdr.detectChanges(); // atualiza o destaque do usuário no ranking
		}
		return this.myUserId;
	}

	private startSearchingFrom(queue: IMatchmakingQueueResponse) {
		this.matchmakingMode = 'SEARCHING';
		const joinedMs = queue.joinedAt ? Date.parse(queue.joinedAt) : Date.now();
		this.searchElapsedSeconds = Number.isNaN(joinedMs)
			? 0
			: Math.max(0, Math.floor((Date.now() - joinedMs) / 1000));
		this.stopSearchClock();
		this.searchClockTimer = setInterval(() => {
			this.searchElapsedSeconds++;
			this.cdr.detectChanges();
		}, 1000);
		this.cdr.detectChanges();
	}

	private stopSearchClock() {
		clearInterval(this.searchClockTimer);
		this.searchClockTimer = undefined;
	}

	private handleNotification(notification: IMatchmakingNotification) {
		if (notification.type === 'MATCH_FOUND' && notification.gameId) {
			this.onMatchFound(
				notification.gameId,
				notification.opponentNickname ?? undefined,
				notification.opponentAvatarUrl,
				notification.myColor
			);
			return;
		}
		if (notification.type === 'QUEUE_EXPIRED') {
			this.handleQueueExpired();
		}
	}

	private onMatchFound(
		gameId: number,
		opponentNickname?: string,
		opponentAvatarUrl?: string | null,
		myColor?: 'WHITE' | 'BLACK' | null
	) {
		this.stopSearchClock();
		const alreadyMatchedThisGame =
			this.matchmakingMode === 'MATCHED' && this.matchedGameId === gameId;

		this.matchedGameId = gameId;
		if (opponentNickname) {
			this.matchedOpponentNickname = opponentNickname;
		} else if (!alreadyMatchedThisGame) {
			this.matchedOpponentNickname = 'Adversário';
		}

		if (opponentAvatarUrl !== undefined) {
			this.matchedOpponentAvatarSrc = this.resolveAvatarUrl(opponentAvatarUrl);
		} else if (!alreadyMatchedThisGame) {
			this.matchedOpponentAvatarSrc = '/userDefault.webp';
		}

		if (myColor) {
			this.matchedColor = myColor;
		}
		this.matchmakingMode = 'MATCHED';
		this.cdr.detectChanges();

		if (!this.redirectTimer) {
			this.redirectTimer = setTimeout(() => {
				this.matchmakingService.disconnect();
				void this.router.navigate(['/partida', gameId]);
			}, 1600);
		}
	}

	sair() {
		this.matchmakingService.disconnect();
		this.authService.logout().subscribe({
			next: () => this.router.navigateByUrl('/acesso'),
			error: (e) =>
				this.snackBar.open(e.error?.message || 'Erro ao sair da conta', 'Fechar', { duration: 3000 }),
		});
	}

	private handleQueueExpired() {
		this.stopSearchClock();
		this.matchmakingService.disconnect();
		this.matchmakingError = 'Tempo limite de busca atingido. Tente buscar novamente.';
		this.matchmakingMode = 'EXPIRED';
		this.cdr.detectChanges();
	}

	private resolveAvatarUrl(avatarUrl?: string | null): string {
		if (!avatarUrl) return '/userDefault.webp';
		return avatarUrl.startsWith('http') ? avatarUrl : `${environment.apiUrl}${avatarUrl}`;
	}

	private async run(action: () => Promise<void>, fallbackMessage: string) {
		if (this.isBusy) return;
		this.isBusy = true;
		this.cdr.detectChanges();

		try {
			await action();
		} catch (e: any) {
			this.snackBar.open(e?.error?.message ?? fallbackMessage, 'Fechar', { duration: 3000 });
			await this.load();
		} finally {
			this.isBusy = false;
			this.cdr.detectChanges();
		}
	}
}

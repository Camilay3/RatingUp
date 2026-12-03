import {
	ChangeDetectorRef,
	Component,
	DestroyRef,
	ElementRef,
	OnDestroy,
	OnInit,
	ViewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { Chessground } from 'chessground';
import Swal from 'sweetalert2';
import { firstValueFrom } from 'rxjs';
import { GameEndReason, GameResult, IGameEvent } from '../../interfaces/chess/IGameEvent';
import { IGameState } from '../../interfaces/chess/IGameState';
import { TimeControlService } from '../../services/chess/time-control.service';
import { ChessAudioService } from '../../services/chess/chess-audio.service';
import { GameService } from '../../services/game/game.service';
import { GameSocketService, SocketConnectionState } from '../../services/game/game-socket.service';
import { AuthService } from '../../services/user/auth.service';
import { PromotionSelectorComponent } from '../modais/promotion-selector/promotion-selector.component';
import { PlayerInfoComponent } from '../player-info/player-info.component';
import { TimeControlBadgeComponent } from '../time-control-badge/time-control-badge.component';
import { AchievementNotifierService } from '../../services/achievements/achievements-notifier.service';
import { AchievementsUnlocked } from '../achievements/achievements-unlocked/achievements-unlocked/achievements-unlocked';
import { GameResultModalComponent } from '../game-result-modal/game-result-modal.component';

const CLOCK_TICK_MS = 100;
// se o servidor ainda não considera o tempo esgotado (latência), tenta de novo depois
const TIMEOUT_RETRY_MS = 1000;

@Component({
	selector: 'app-game-board',
	standalone: true,
	imports: [
		MatDialogModule,
		RouterLink,
		PlayerInfoComponent,
		TimeControlBadgeComponent,
		AchievementsUnlocked,
		GameResultModalComponent,
	],
	templateUrl: './game-board.html',
	styleUrl: './game-board.scss',
})
export class GameBoard implements OnInit, OnDestroy {
	@ViewChild('board', { static: true }) boardRef!: ElementRef;

	gameId!: number;
	myColor: 'white' | 'black' = 'white';
	turn: 'WHITE' | 'BLACK' = 'WHITE';
	gameStatus = 'WAITING';
	boardStatus = 'NORMAL';
	opponentNickname: string | null = null;
	errorMessage = '';
	moves: { from: string; to: string; mine: boolean }[] = [];

	isLoading = true;
	isResigning = false;

	// nomes, títulos, ratings e controle de tempo
	myNickname = '';
	myTitle: string | null = null;
	opponentTitle: string | null = null;
	myRating: number | null = null;
	opponentRating: number | null = null;
	myRatingChange: number | null = null;
	opponentRatingChange: number | null = null;
	categoryText = '';
	initialTimeSeconds = 0;
	incrementSeconds = 0;

	// relógios (ms restantes) de cada cor
	whiteTimeMs: number | null = null;
	blackTimeMs: number | null = null;

	// resultado e presença/conexão
	result: GameResult | null = null;
	endReason: GameEndReason | null = null;
	connectionState: SocketConnectionState = 'CONNECTED';
	opponentDisconnected = false;
	opponentReconnectSeconds: number | null = null;
	myMaterialAdvantage = 0;
	opponentMaterialAdvantage = 0;
	showResultModal = false;
	legalMoves: Record<string, string[]> = {};

	private achievementsChecked = false;
	private achievementsRetry?: ReturnType<typeof setTimeout>;
	private opponentDisconnectTimer?: ReturnType<typeof setInterval>;


	private cg: any;
	private lastMove = 0;
	private currentFen = '';
	// true quando myRating/opponentRating já incluem a variação da partida
	private ratingsSettled = false;

	// o servidor é a fonte de verdade: o relógio local só interpola entre duas mensagens
	private clockAnchor = { white: 0, black: 0, at: 0 };
	private clockTimer?: ReturnType<typeof setInterval>;
	private claimingTimeout = false;
	private claimRetryAt = 0;

	constructor(
		private route: ActivatedRoute,
		private router: Router,
		private dialog: MatDialog,
		private gameService: GameService,
		private socket: GameSocketService,
		private authService: AuthService,
		private cdr: ChangeDetectorRef,
		private destroyRef: DestroyRef,
		private timeControlService: TimeControlService,
		private notifier: AchievementNotifierService,
		private chessAudio: ChessAudioService,
	) {}

	get isMyTurn(): boolean {
		return this.gameStatus === 'IN_PROGRESS' && this.turn === this.myColor.toUpperCase();
	}

	get opponentColor(): 'white' | 'black' {
		return this.myColor === 'white' ? 'black' : 'white';
	}

	get canResign(): boolean {
		return this.gameStatus === 'IN_PROGRESS' && !this.isResigning;
	}

	get myTimeMs(): number | null {
		return this.myColor === 'white' ? this.whiteTimeMs : this.blackTimeMs;
	}

	get opponentTimeMs(): number | null {
		return this.myColor === 'white' ? this.blackTimeMs : this.whiteTimeMs;
	}

	get resultText(): string {
		const iAmWhite = this.myColor === 'white';
		const iWon =
			(this.result === 'WHITE_WINS' && iAmWhite) || (this.result === 'BLACK_WINS' && !iAmWhite);

		if (this.result === 'DRAW' || this.boardStatus === 'DRAW') return 'Empate';
		if (this.endReason === 'TIMEOUT') {
			return iWon ? 'Tempo esgotado: você venceu!' : 'Tempo esgotado: você perdeu';
		}
		if (this.endReason === 'RESIGNATION') {
			return iWon ? 'O adversário desistiu: você venceu!' : 'Você desistiu da partida';
		}
		if (this.endReason === 'ABANDONMENT') {
			return iWon ? 'O adversário abandonou a partida: você venceu!' : 'Partida encerrada por abandono';
		}
		if (this.result) {
			return iWon ? 'Xeque-mate: você venceu!' : 'Xeque-mate: você perdeu';
		}
		// fallback para eventos sem result
		if (this.boardStatus === 'CHECKMATE') {
			return this.turn === this.myColor.toUpperCase()
				? 'Xeque-mate: você perdeu'
				: 'Xeque-mate: você venceu!';
		}
		return 'Partida encerrada';
	}

	get gameOutcome(): 'WIN' | 'LOSS' | 'DRAW' {
		if (this.result === 'DRAW' || this.boardStatus === 'DRAW') return 'DRAW';
		const iAmWhite = this.myColor === 'white';
		if (this.result === 'WHITE_WINS') return iAmWhite ? 'WIN' : 'LOSS';
		if (this.result === 'BLACK_WINS') return iAmWhite ? 'LOSS' : 'WIN';
		if (this.boardStatus === 'CHECKMATE') {
			return this.turn === this.myColor.toUpperCase() ? 'LOSS' : 'WIN';
		}
		return 'DRAW';
	}

	get myMovesCount(): number {
		if (this.moves.length > 0) {
			return this.moves.filter((m) => m.mine).length;
		}
		return this.myColor === 'white'
			? Math.ceil(this.lastMove / 2)
			: Math.floor(this.lastMove / 2);
	}

	get opponentMovesCount(): number {
		if (this.moves.length > 0) {
			return this.moves.filter((m) => !m.mine).length;
		}
		return Math.max(0, this.lastMove - this.myMovesCount);
	}

	async ngOnInit() {
		this.gameId = Number(this.route.snapshot.paramMap.get('id'));

		this.notifier.clear();
		this.notifier.init(); 

		try {
			const [state] = await Promise.all([
				this.gameService.getGame(this.gameId),
				this.loadMyNickname(),
			]);
			this.applyState(state);

			this.cg = Chessground(this.boardRef.nativeElement, {
				fen: state.fen,
				orientation: this.myColor,
				turnColor: this.turn.toLowerCase(),
				check: this.boardStatus === 'CHECK' || this.boardStatus === 'CHECKMATE',
				promovable: { enabled: false },
				movable: {
					free: false,
					color: this.isMyTurn ? this.myColor : undefined,
					dests: this.toDests(this.legalMoves),
					showDests: true,
					events: { after: (orig: string, dest: string) => this.onMove(orig, dest) },
				},
			});
		} catch (e: any) {
			this.errorMessage = e?.error?.message ?? 'Não foi possível carregar a partida.';
			this.isLoading = false;
			this.cdr.detectChanges();
			return;
		}

		this.socket.events$
			.pipe(takeUntilDestroyed(this.destroyRef))
			.subscribe(event => this.apply(event));

		this.socket.connectionState$
			?.pipe(takeUntilDestroyed(this.destroyRef))
			.subscribe((state) => {
				this.connectionState = state;
				this.cdr.detectChanges();
			});

		this.socket.connect(this.gameId, () => this.sync());
		this.isLoading = false;
		this.cdr.detectChanges();
	}

	ngOnDestroy() {
		this.stopClock();
		this.clearOpponentDisconnect();
		clearTimeout(this.achievementsRetry);
		this.socket.disconnect();
		this.cg?.destroy();
	}

	voltar() {
		this.router.navigateByUrl('/jogar');
	}

	jogarNovamente() {
		this.showResultModal = false;
		this.router.navigateByUrl(
			`/jogar?autoSearch=1&initial=${this.initialTimeSeconds}&increment=${this.incrementSeconds}`
		);
	}

	verPerfil() {
		this.showResultModal = false;
		this.router.navigateByUrl('/perfil');
	}

	abrirResultado() {
		this.showResultModal = true;
	}

	fecharResultado() {
		this.showResultModal = false;
	}

	async cancelar() {
		try {
			await this.gameService.cancelGame(this.gameId);
			this.voltar();
		} catch (e: any) {
			this.errorMessage = e?.error?.message ?? 'Não foi possível cancelar a partida.';
			this.cdr.detectChanges();
		}
	}

	async desistir() {
		if (!this.canResign) return;

		const { isConfirmed } = await Swal.fire({
			title: 'Desistir da partida?',
			text: 'Você perde a partida e seu rating será atualizado.',
			icon: 'warning',
			showCancelButton: true,
			confirmButtonText: 'Desistir',
			cancelButtonText: 'Continuar jogando',
			confirmButtonColor: '#cc3434',
			customClass: {
				popup: 'resign-confirm-popup',
				actions: 'resign-confirm-actions',
				confirmButton: 'resign-confirm-btn',
				cancelButton: 'resign-cancel-btn',
			},
		});
		if (!isConfirmed) return;

		this.errorMessage = '';
		this.isResigning = true;
		this.cdr.detectChanges();

		try {
			// REST responde com o evento RESIGNED; o mesmo evento também chega pelo WebSocket
			// (o tratamento é idempotente, então a duplicidade é inofensiva)
			const event = await this.gameService.resign(this.gameId);
			this.apply(event);
		} catch (e: any) {
			this.errorMessage = e?.error?.message ?? 'Não foi possível desistir da partida.';
			this.sync(); // a partida pode já ter terminado (409/400): reconcilia com o servidor
		} finally {
			this.isResigning = false;
			this.cdr.detectChanges();
		}
	}

	async onMove(orig: string, dest: string) {
		this.errorMessage = '';

		let promotion: string | undefined;
		const piece = this.cg.state.pieces.get(dest);
		if (piece?.role === 'pawn' && (dest[1] === '8' || dest[1] === '1')) {
			promotion = await this.askPromotion();
			if (!promotion) {
				this.resetBoard();
				return;
			}
		}

		try {
			const event = await this.gameService.move(this.gameId, orig, dest, promotion);
			this.apply(event);
		} catch (e: any) {
			this.resetBoard();
			this.errorMessage = e?.error?.message ?? 'Não foi possível realizar o lance.';
			this.cdr.detectChanges();
		}
	}

	private askPromotion(): Promise<string | undefined> {
		const dialogRef = this.dialog.open(PromotionSelectorComponent, {
			width: 'auto',
			panelClass: 'custom-edit-dialog',
			disableClose: true,
			data: { color: this.myColor },
		});
		return firstValueFrom(dialogRef.afterClosed());
	}

	private async loadMyNickname() {
		try {
			const resp = await firstValueFrom(this.authService.me());
			this.myNickname = resp.data.nickname;
			this.myTitle = resp.data.activeTitle ?? 'Iniciante';
		} catch {
			// sem o apelido a UI mostra "Você"
		}
	}

	private apply(e: IGameEvent) {
		if (e.type === 'STARTED') {
			this.sync();
			return;
		}

		if (e.type === 'PLAYER_DISCONNECTED') {
			if (e.affectedSide === this.opponentColor.toUpperCase()) {
				this.startOpponentDisconnectCountdown(e.reconnectGraceSeconds ?? 60);
			}
			return;
		}

		if (e.type === 'PLAYER_RECONNECTED') {
			if (e.affectedSide === this.opponentColor.toUpperCase()) {
				this.clearOpponentDisconnect();
			}
			return;
		}

		// RESIGNED/TIMEOUT/ABANDONED repetem o moveNumber do último lance: precisam vir ANTES do guard abaixo
		if (e.type === 'RESIGNED' || e.type === 'TIMEOUT' || e.type === 'ABANDONED') {
			this.clearOpponentDisconnect();
			this.currentFen = e.fen;
			this.legalMoves = {};
			this.setClocks(e.whiteTimeMs, e.blackTimeMs);
			this.updateMaterialScores(e.fen);
			this.onFinished(e);
			this.refreshBoard(e.fen);
			return;
		}

		if (e.moveNumber <= this.lastMove) return;

		this.errorMessage = '';
		this.lastMove = e.moveNumber;
		this.currentFen = e.fen;
		this.turn = e.turn;
		this.gameStatus = e.gameStatus;
		this.boardStatus = e.boardStatus;
		this.legalMoves = e.legalMoves ?? {};
		this.setClocks(e.whiteTimeMs, e.blackTimeMs);
		this.updateMaterialScores(e.fen);

		this.moves = [
			...this.moves,
			{ from: e.from!, to: e.to!, mine: e.turn !== this.myColor.toUpperCase() },
		];

		this.chessAudio.playMoveSound({ boardStatus: e.boardStatus, capture: e.capture });
		if (e.gameStatus === 'FINISHED') this.onFinished(e);
		else this.startClock();
		this.refreshBoard(e.fen, [e.from!, e.to!]);
	}

	private onFinished(e: IGameEvent) {
		this.clearOpponentDisconnect();
		this.gameStatus = 'FINISHED';
		this.turn = e.turn;
		this.boardStatus = e.boardStatus;
		this.result = e.result ?? this.result;
		this.endReason = e.endReason ?? this.endReason;
		this.showResultModal = true;
		this.stopClock();
		this.settleRatings(e);
		this.checkAchievements();
	}

	// aplica a variação de rating uma única vez (o estado do servidor, se já pós-jogo, prevalece)
	private settleRatings(e: IGameEvent) {
		if (this.ratingsSettled) return;
		if (e.whiteRatingChange == null || e.blackRatingChange == null) {
			this.sync(); // evento sem variação: busca o estado final no servidor
			return;
		}

		const mine = this.myColor === 'white' ? e.whiteRatingChange : e.blackRatingChange;
		const theirs = this.myColor === 'white' ? e.blackRatingChange : e.whiteRatingChange;

		if (this.myRating != null) this.myRating += mine;
		if (this.opponentRating != null) this.opponentRating += theirs;
		this.myRatingChange = mine;
		this.opponentRatingChange = theirs;
		this.ratingsSettled = true;
	}

	// ---------- relógios ----------

	private setClocks(white?: number | null, black?: number | null) {
		if (white == null || black == null) return;
		this.whiteTimeMs = white;
		this.blackTimeMs = black;
		this.clockAnchor = { white, black, at: Date.now() };
	}

	private startClock() {
		if (this.clockTimer) return;
		this.clockTimer = setInterval(() => this.tick(), CLOCK_TICK_MS);
	}

	private stopClock() {
		clearInterval(this.clockTimer);
		this.clockTimer = undefined;
	}

	// só o relógio de quem tem a vez diminui; o do outro fica parado
	private tick() {
		if (this.gameStatus !== 'IN_PROGRESS') {
			this.stopClock();
			return;
		}

		const elapsed = Date.now() - this.clockAnchor.at;
		let remaining: number;
		if (this.turn === 'WHITE') {
			remaining = this.whiteTimeMs = Math.max(0, this.clockAnchor.white - elapsed);
		} else {
			remaining = this.blackTimeMs = Math.max(0, this.clockAnchor.black - elapsed);
		}
		this.cdr.detectChanges();

		if (remaining === 0) this.claimTimeout();
	}

	// o servidor confere o relógio e encerra a partida (quem chegar primeiro, qualquer dos dois jogadores)
	private async claimTimeout() {
		if (this.claimingTimeout || Date.now() < this.claimRetryAt) return;
		this.claimingTimeout = true;

		try {
			const event = await this.gameService.claimTimeout(this.gameId);
			this.apply(event);
		} catch {
			this.claimRetryAt = Date.now() + TIMEOUT_RETRY_MS;
			await this.sync(); // reancora os relógios com o tempo real do servidor
		} finally {
			this.claimingTimeout = false;
			this.cdr.detectChanges();
		}
	}

	private async sync() {
	try {
		const s = await this.gameService.getGame(this.gameId);
		if (s.moveNumber < this.lastMove) return;

		const estavaEmAndamento = this.gameStatus === 'IN_PROGRESS';
		this.applyState(s);
		this.refreshBoard(s.fen);

		// a partida acabou enquanto o front não estava sabendo
		if (estavaEmAndamento && s.gameStatus === 'FINISHED') {
			this.showResultModal = true;
			this.checkAchievements();
		}
		} catch {
		}
	}

	private applyState(s: IGameState) {
		this.myColor = s.myColor === 'WHITE' ? 'white' : 'black';
		this.lastMove = s.moveNumber;
		this.currentFen = s.fen;
		this.turn = s.turn;
		this.gameStatus = s.gameStatus;
		this.boardStatus = s.boardStatus;
		this.legalMoves = s.legalMoves ?? {};
		this.opponentNickname = s.opponentNickname;
		if (s.myTitle) this.myTitle = s.myTitle;
		this.opponentTitle = s.opponentTitle ?? null;

		this.myRating = s.myRating;
		this.opponentRating = s.opponentRating;
		this.result = s.result;
		this.endReason = s.endReason;
		this.categoryText = this.timeControlService.categoryLabel(s.timeControlCategory);
		this.initialTimeSeconds = s.initialTimeSeconds;
		this.incrementSeconds = s.incrementSeconds;

		this.setClocks(s.whiteTimeMs, s.blackTimeMs);
		this.updateMaterialScores(s.fen);
		if (s.movesPlayed?.length && this.moves.length < s.movesPlayed.length) {
			this.moves = s.movesPlayed.map((uci, idx) => ({
				from: uci.slice(0, 2),
				to: uci.slice(2, 4),
				mine: (idx % 2 === 0) === (this.myColor === 'white'),
			}));
		}

		if (s.gameStatus === 'IN_PROGRESS') {
			this.startClock();
			if (s.opponentDisconnected) {
				this.startOpponentDisconnectCountdown(s.opponentReconnectRemainingSeconds ?? 60);
			} else {
				this.clearOpponentDisconnect();
			}
		} else {
			this.stopClock();
			this.clearOpponentDisconnect();
		}

		// partida encerrada: os ratings do servidor já incluem a variação
		this.ratingsSettled = s.gameStatus === 'FINISHED';
		if (this.ratingsSettled) this.myRatingChange = s.myRatingChange;
	}

	private startOpponentDisconnectCountdown(seconds: number) {
		this.clearOpponentDisconnect();
		this.opponentDisconnected = true;
		this.opponentReconnectSeconds = Math.max(0, Math.ceil(seconds));
		this.opponentDisconnectTimer = setInterval(() => {
			if (this.opponentReconnectSeconds == null || this.opponentReconnectSeconds <= 0) {
				clearInterval(this.opponentDisconnectTimer);
				this.opponentDisconnectTimer = undefined;
				return;
			}
			this.opponentReconnectSeconds--;
			this.cdr.detectChanges();
		}, 1000);
		this.cdr.detectChanges();
	}

	private clearOpponentDisconnect() {
		clearInterval(this.opponentDisconnectTimer);
		this.opponentDisconnectTimer = undefined;
		if (this.opponentDisconnected || this.opponentReconnectSeconds !== null) {
			this.opponentDisconnected = false;
			this.opponentReconnectSeconds = null;
			this.cdr.detectChanges();
		}
	}

	private updateMaterialScores(fen: string) {
		const boardPart = (fen || '').split(' ')[0];
		if (!boardPart.includes('/')) {
			this.myMaterialAdvantage = 0;
			this.opponentMaterialAdvantage = 0;
			return;
		}

		const weights: Record<string, number> = { p: 1, n: 3, b: 3, r: 5, q: 9 };
		let white = 0;
		let black = 0;
		for (const ch of boardPart) {
			const weight = weights[ch.toLowerCase()];
			if (!weight) continue;
			if (ch >= 'A' && ch <= 'Z') white += weight;
			else black += weight;
		}

		const whiteBalance = white - black;
		const myBalance = this.myColor === 'white' ? whiteBalance : -whiteBalance;
		this.myMaterialAdvantage = Math.max(0, myBalance);
		this.opponentMaterialAdvantage = Math.max(0, -myBalance);
	}

	private toDests(moves: Record<string, string[]>): Map<string, string[]> {
		if (!this.isMyTurn) return new Map();
		return new Map(Object.entries(moves));
	}

	private refreshBoard(fen: string, lastMove?: [string, string]) {
		const config: any = {
			fen,
			orientation: this.myColor,
			turnColor: this.turn.toLowerCase(),
			check: this.boardStatus === 'CHECK' || this.boardStatus === 'CHECKMATE',
			movable: {
				free: false,
				color: this.isMyTurn ? this.myColor : undefined,
				dests: this.toDests(this.legalMoves),
				showDests: true,
			},
		};
		if (lastMove) config.lastMove = lastMove;

		this.cg?.set(config);
		this.cdr.detectChanges();
	}

	private resetBoard() {
		this.cg.cancelPremove();
		this.refreshBoard(this.currentFen);
	}

	// consulta as conquistas uma única vez por partida; a segunda chamada cobre o caso
	// de o servidor terminar de calcular depois de enviar o evento de fim
	private checkAchievements() {
		if (this.achievementsChecked) return;
		this.achievementsChecked = true;

		this.notifier.checkNewUnlocks();
		this.achievementsRetry = setTimeout(() => this.notifier.checkNewUnlocks(), 2000);
	}
}

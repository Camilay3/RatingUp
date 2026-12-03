import {
	AfterViewInit,
	Component,
	ElementRef,
	OnDestroy,
	ViewChild,
	effect,
	input,
	signal,
} from '@angular/core';
import { Chessground } from 'chessground';
import { IAdminBoardContentPayload } from '../../../../../interfaces/admin/IAdminLessonContent';
import { SubtopicType } from '../../../../../interfaces/admin/IAdminSubtopic';

const DEFAULT_FEN = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';

@Component({
	selector: 'app-admin-lesson-preview',
	templateUrl: './admin-lesson-preview.component.html',
	styleUrls: ['./admin-lesson-preview.component.scss'],
})
export class AdminLessonPreviewComponent implements AfterViewInit, OnDestroy {
	@ViewChild('previewBoard') previewBoardRef?: ElementRef<HTMLDivElement>;

	readonly title = input.required<string>();
	readonly type = input.required<SubtopicType>();
	readonly content = input<string | null>(null);
	readonly board = input<IAdminBoardContentPayload | null>(null);
	readonly questionText = input<string | null>(null);
	readonly options = input<{ id: number; optionText: string; isCorrect: boolean }[]>([]);

	// Estado de preview do tabuleiro
	readonly boardMoveIndex = signal(0);
	readonly boardFeedback = signal<{ kind: 'idle' | 'ok' | 'error' | 'done'; text: string }>({
		kind: 'idle',
		text: 'Mova uma peça no tabuleiro para testar a sequência configurada.',
	});

	// Estado de preview do quiz
	readonly selectedOptionId = signal<number | null>(null);
	readonly quizResult = signal<'idle' | 'correct' | 'wrong'>('idle');

	private cg: any = null;

	constructor() {
		effect(() => {
			this.board();
			this.type();
			this.resetBoardPreview();
		});

		effect(() => {
			this.questionText();
			this.options();
			this.selectedOptionId.set(null);
			this.quizResult.set('idle');
		});
	}

	ngAfterViewInit(): void {
		if (this.type() === 'BOARD') {
			this.initChessground();
		}
	}

	ngOnDestroy(): void {
		try {
			this.cg?.destroy?.();
		} catch {
			this.cg = null;
		}
	}

	resetBoardPreview(): void {
		this.boardMoveIndex.set(0);
		this.boardFeedback.set({
			kind: 'idle',
			text: 'Mova uma peça no tabuleiro para testar a sequência configurada.',
		});
		const fen = this.board()?.initialFen || DEFAULT_FEN;
		if (this.cg) {
			try {
				this.cg.set({
					fen,
					movable: { free: true, color: 'both' },
				});
			} catch {
				// Ignorado em ambiente de teste
			}
		}
	}

	selectQuizOption(id: number): void {
		if (this.quizResult() === 'correct') return;
		this.selectedOptionId.set(id);
		this.quizResult.set('idle');
	}

	confirmQuizAnswer(): void {
		const chosen = this.options().find((o) => o.id === this.selectedOptionId());
		if (!chosen) return;
		this.quizResult.set(chosen.isCorrect ? 'correct' : 'wrong');
	}

	resetQuizPreview(): void {
		this.selectedOptionId.set(null);
		this.quizResult.set('idle');
	}

	private initChessground(): void {
		if (!this.previewBoardRef?.nativeElement) return;
		try {
			this.cg = Chessground(this.previewBoardRef.nativeElement, {
				fen: this.board()?.initialFen || DEFAULT_FEN,
				movable: {
					free: true,
					color: 'both',
					events: {
						after: (orig: string, dest: string) => this.handlePreviewMove(orig, dest),
					},
				},
			});
		} catch {
			this.cg = null;
		}
	}

	private handlePreviewMove(orig: string, dest: string): void {
		const config = this.board();
		if (!config?.solutionMoves) return;

		const solution = config.solutionMoves
			.split(',')
			.map((m) => m.trim().toLowerCase())
			.filter(Boolean);
		const opponent = (config.opponentMoves ?? '')
			.split(',')
			.map((m) => m.trim().toLowerCase())
			.filter(Boolean);

		const idx = this.boardMoveIndex();
		const played = `${orig}${dest}`.toLowerCase();
		const expected = solution[idx];

		if (!expected || !expected.startsWith(played)) {
			this.boardFeedback.set({
				kind: 'error',
				text: `Lance incorreto (${played}). A posição foi reiniciada.`,
			});
			this.boardMoveIndex.set(0);
			try {
				this.cg?.set({ fen: config.initialFen });
			} catch {
				// Ignorado
			}
			return;
		}

		const nextIdx = idx + 1;
		if (nextIdx >= solution.length) {
			this.boardMoveIndex.set(nextIdx);
			this.boardFeedback.set({
				kind: 'done',
				text: 'Exercício concluído! O aluno avançaria para a próxima fase.',
			});
			return;
		}

		const oppMove = opponent[idx];
		if (oppMove && oppMove.length >= 4) {
			try {
				this.cg?.move(oppMove.slice(0, 2), oppMove.slice(2, 4));
			} catch {
				// Ignorado
			}
		}

		this.boardMoveIndex.set(nextIdx);
		this.boardFeedback.set({
			kind: 'ok',
			text: `Lance correto (${nextIdx}/${solution.length})! Faça o próximo movimento.`,
		});
	}
}

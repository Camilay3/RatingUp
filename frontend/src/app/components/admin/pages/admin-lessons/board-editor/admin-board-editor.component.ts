import { HttpErrorResponse } from '@angular/common/http';
import {
	AfterViewInit,
	Component,
	ElementRef,
	OnDestroy,
	ViewChild,
	effect,
	inject,
	input,
	output,
	signal,
} from '@angular/core';
import {
	AbstractControl,
	FormBuilder,
	ReactiveFormsModule,
	ValidationErrors,
	Validators,
} from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Chessground } from 'chessground';
import {
	IAdminBoardContent,
	IAdminBoardContentPayload,
} from '../../../../../interfaces/admin/IAdminLessonContent';
import { AdminLessonContentService } from '../../../../../services/admin/admin-lesson-content.service';
import { AdminConfirmDialogComponent } from '../../../shared/admin-confirm-dialog/admin-confirm-dialog.component';

const START_FEN = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
const KINGS_ONLY_FEN = '4k3/8/8/8/8/8/8/4K3 w - - 0 1';
const UCI_LIST_REGEX = /^([a-h][1-8][a-h][1-8][qrbn]?)(\s*,\s*[a-h][1-8][a-h][1-8][qrbn]?)*$/;

function fenFormatValidator(control: AbstractControl): ValidationErrors | null {
	const value = String(control.value ?? '').trim();
	if (!value) return null;

	const parts = value.split(/\s+/);
	if (parts.length < 4 || parts.length > 6) {
		return { invalidFen: true };
	}
	const ranks = parts[0].split('/');
	if (ranks.length !== 8 || ranks.some((r) => !/^[1-8pnbrqkPNBRQK]+$/.test(r))) {
		return { invalidFen: true };
	}
	if (parts[1] !== 'w' && parts[1] !== 'b') {
		return { invalidFen: true };
	}
	return null;
}

@Component({
	selector: 'app-admin-board-editor',
	imports: [ReactiveFormsModule, AdminConfirmDialogComponent],
	templateUrl: './admin-board-editor.component.html',
	styleUrls: ['./admin-board-editor.component.scss'],
})
export class AdminBoardEditorComponent implements AfterViewInit, OnDestroy {
	@ViewChild('editorBoard') boardRef?: ElementRef<HTMLDivElement>;

	private readonly fb = inject(FormBuilder);
	private readonly lessonService = inject(AdminLessonContentService);
	private readonly snackBar = inject(MatSnackBar);

	readonly subtopicId = input.required<number>();
	readonly board = input<IAdminBoardContent | null>(null);

	readonly boardChanged = output<IAdminBoardContent | null>();
	readonly draftChanged = output<IAdminBoardContentPayload>();

	readonly interactionMode = signal<'setup' | 'record-solution' | 'record-opponent'>('setup');
	readonly activeColor = signal<'w' | 'b'>('w');
	readonly orientation = signal<'white' | 'black'>('white');
	readonly isSaving = signal(false);
	readonly showDeleteConfirm = signal(false);

	private cg: any = null;

	readonly form = this.fb.group({
		initialFen: [START_FEN, [Validators.required, Validators.maxLength(100), fenFormatValidator]],
		solutionMoves: ['', [Validators.required, Validators.maxLength(500), Validators.pattern(UCI_LIST_REGEX)]],
		opponentMoves: ['', [Validators.maxLength(255), Validators.pattern(UCI_LIST_REGEX)]],
		practiceExplanation: ['', [Validators.maxLength(5000)]],
	});

	constructor() {
		effect(() => {
			const current = this.board();
			const fen = current?.initialFen || START_FEN;
			const parts = fen.trim().split(/\s+/);
			this.activeColor.set(parts[1] === 'b' ? 'b' : 'w');

			this.form.reset(
				{
					initialFen: fen,
					solutionMoves: current?.solutionMoves ?? '',
					opponentMoves: current?.opponentMoves ?? '',
					practiceExplanation: current?.practiceExplanation ?? '',
				},
				{ emitEvent: false }
			);
			this.syncBoardToFen(fen);
			this.emitDraft();
		});

		this.form.valueChanges.subscribe(() => this.emitDraft());
	}

	ngAfterViewInit(): void {
		if (!this.boardRef?.nativeElement) return;
		try {
			this.cg = Chessground(this.boardRef.nativeElement, {
				fen: this.form.controls.initialFen.value || START_FEN,
				orientation: this.orientation(),
				movable: {
					free: true,
					color: 'both',
					events: {
						after: (orig: string, dest: string) => this.handleBoardMove(orig, dest),
					},
				},
				draggable: {
					deleteOnDropOff: true,
				},
			});
		} catch {
			this.cg = null;
		}
	}

	ngOnDestroy(): void {
		try {
			this.cg?.destroy?.();
		} catch {
			this.cg = null;
		}
	}

	setTurn(turn: 'w' | 'b'): void {
		this.activeColor.set(turn);
		const rawFen = (this.form.controls.initialFen.value || START_FEN).trim();
		const parts = rawFen.split(/\s+/);
		if (parts.length >= 2) {
			parts[1] = turn;
			this.form.controls.initialFen.setValue(parts.join(' '));
		}
	}

	flipBoard(): void {
		const next = this.orientation() === 'white' ? 'black' : 'white';
		this.orientation.set(next);
		try {
			this.cg?.set({ orientation: next });
		} catch {
			// Ignorado em ambiente sem DOM gráfico
		}
	}

	applyPreset(preset: 'start' | 'kings'): void {
		const fen = preset === 'start' ? START_FEN : KINGS_ONLY_FEN;
		this.activeColor.set('w');
		this.form.controls.initialFen.setValue(fen);
		this.syncBoardToFen(fen);
	}

	applyFenToBoard(): void {
		const fen = (this.form.controls.initialFen.value ?? '').trim();
		if (!fen || this.form.controls.initialFen.invalid) {
			this.form.controls.initialFen.markAsTouched();
			return;
		}
		const parts = fen.split(/\s+/);
		if (parts[1] === 'w' || parts[1] === 'b') {
			this.activeColor.set(parts[1]);
		}
		this.syncBoardToFen(fen);
	}

	handleBoardMove(orig: string, dest: string): void {
		const mode = this.interactionMode();
		if (mode === 'setup') {
			const placement = this.cg?.getFen?.();
			if (placement) {
				const currentParts = (this.form.controls.initialFen.value || START_FEN).trim().split(/\s+/);
				const suffix = currentParts.length >= 6 ? currentParts.slice(2, 6).join(' ') : '- - 0 1';
				this.form.controls.initialFen.setValue(`${placement} ${this.activeColor()} ${suffix}`);
			}
			return;
		}

		const move = `${orig}${dest}`.toLowerCase();
		const control =
			mode === 'record-solution' ? this.form.controls.solutionMoves : this.form.controls.opponentMoves;
		const existing = (control.value ?? '').trim();
		control.setValue(existing ? `${existing},${move}` : move);
	}

	saveBoard(): void {
		if (this.form.invalid) {
			this.form.markAllAsTouched();
			return;
		}
		if (this.isSaving()) return;

		const payload = this.buildPayload();
		this.isSaving.set(true);

		const request$ = this.board()
			? this.lessonService.updateBoardContent(this.subtopicId(), payload)
			: this.lessonService.createBoardContent(this.subtopicId(), payload);

		request$.subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.boardChanged.emit(res.data);
				this.snackBar.open(res.message || 'Tabuleiro salvo com sucesso!', 'Fechar', {
					duration: 3000,
					panelClass: ['snack-success'],
				});
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				const body = err?.error as { message?: string } | undefined;
				this.snackBar.open(body?.message || 'Erro ao salvar posição de tabuleiro.', 'Fechar', {
					duration: 4500,
				});
			},
		});
	}

	confirmDeleteBoard(): void {
		if (this.board()) {
			this.showDeleteConfirm.set(true);
		}
	}

	cancelDeleteBoard(): void {
		if (!this.isSaving()) {
			this.showDeleteConfirm.set(false);
		}
	}

	executeDeleteBoard(): void {
		if (!this.board() || this.isSaving()) return;
		this.isSaving.set(true);

		this.lessonService.deleteBoardContent(this.subtopicId()).subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.showDeleteConfirm.set(false);
				this.boardChanged.emit(null);
				this.snackBar.open(res.message || 'Tabuleiro removido com sucesso!', 'Fechar', {
					duration: 3000,
					panelClass: ['snack-success'],
				});
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				this.showDeleteConfirm.set(false);
				const body = err?.error as { message?: string } | undefined;
				this.snackBar.open(body?.message || 'Erro ao remover tabuleiro.', 'Fechar', {
					duration: 4000,
				});
			},
		});
	}

	private syncBoardToFen(fen: string): void {
		try {
			this.cg?.set({ fen, orientation: this.orientation() });
		} catch {
			// Ignorado quando Chessground ainda não está montado
		}
	}

	private buildPayload(): IAdminBoardContentPayload {
		const raw = this.form.getRawValue();
		const opp = (raw.opponentMoves ?? '').trim();
		const exp = (raw.practiceExplanation ?? '').trim();
		return {
			initialFen: (raw.initialFen ?? '').trim(),
			solutionMoves: (raw.solutionMoves ?? '').trim(),
			opponentMoves: opp ? opp : null,
			practiceExplanation: exp ? exp : null,
		};
	}

	private emitDraft(): void {
		this.draftChanged.emit(this.buildPayload());
	}
}

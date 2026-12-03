import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import {
	FormArray,
	FormBuilder,
	FormsModule,
	ReactiveFormsModule,
	Validators,
} from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { switchMap } from 'rxjs';
import {
	IAdminQuizOption,
	IAdminQuizQuestion,
} from '../../../../../interfaces/admin/IAdminLessonContent';
import { AdminLessonContentService } from '../../../../../services/admin/admin-lesson-content.service';
import { AdminConfirmDialogComponent } from '../../../shared/admin-confirm-dialog/admin-confirm-dialog.component';

export interface QuizDraftPreview {
	questionText: string;
	options: { id: number; optionText: string; isCorrect: boolean }[];
}

@Component({
	selector: 'app-admin-quiz-editor',
	imports: [FormsModule, ReactiveFormsModule, AdminConfirmDialogComponent],
	templateUrl: './admin-quiz-editor.component.html',
	styleUrls: ['./admin-quiz-editor.component.scss'],
})
export class AdminQuizEditorComponent {
	private readonly fb = inject(FormBuilder);
	private readonly lessonService = inject(AdminLessonContentService);
	private readonly snackBar = inject(MatSnackBar);

	readonly subtopicId = input.required<number>();
	readonly question = input<IAdminQuizQuestion | null>(null);

	readonly questionChanged = output<IAdminQuizQuestion | null>();
	readonly draftChanged = output<QuizDraftPreview>();

	readonly isBusy = signal(false);
	readonly questionTextEdit = signal('');
	readonly optionEdits = signal<Record<number, string>>({});
	readonly newOptionText = signal('');
	readonly newOptionCorrect = signal(false);

	readonly confirmDialog = signal<{
		title: string;
		message: string;
		confirmLabel: string;
		run: () => void;
	} | null>(null);

	private readonly draftVersion = signal(0);

	readonly createForm = this.fb.group({
		questionText: ['', [Validators.required, Validators.maxLength(5000)]],
		options: this.fb.array([this.buildOptionGroup(true), this.buildOptionGroup(false)]),
	});

	readonly draftValidationError = computed(() => {
		this.draftVersion();
		if (this.question()) return null;
		return this.validateDraftOptions(this.getCreateOptionsRaw());
	});

	constructor() {
		effect(() => {
			const q = this.question();
			if (q) {
				this.questionTextEdit.set(q.questionText);
				const map: Record<number, string> = {};
				for (const opt of q.options) {
					map[opt.id] = opt.optionText;
				}
				this.optionEdits.set(map);
				this.draftChanged.emit({
					questionText: q.questionText,
					options: q.options.map((o) => ({
						id: o.id,
						optionText: o.optionText,
						isCorrect: o.isCorrect,
					})),
				});
			} else {
				this.resetCreateForm();
				this.emitCreateDraft();
			}
		});

		this.createForm.valueChanges.subscribe(() => {
			if (!this.question()) {
				this.emitCreateDraft();
			}
		});
	}

	get optionsArray(): FormArray {
		return this.createForm.controls.options;
	}

	addDraftOption(): void {
		this.optionsArray.push(this.buildOptionGroup(false));
		this.emitCreateDraft();
	}

	removeDraftOption(index: number): void {
		if (this.optionsArray.length <= 2) return;
		const wasCorrect = Boolean(this.optionsArray.at(index).get('isCorrect')?.value);
		this.optionsArray.removeAt(index);
		if (wasCorrect && this.optionsArray.length > 0) {
			this.optionsArray.at(0).get('isCorrect')?.setValue(true);
		}
		this.emitCreateDraft();
	}

	setDraftCorrect(selectedIndex: number): void {
		this.optionsArray.controls.forEach((ctrl, idx) => {
			ctrl.get('isCorrect')?.setValue(idx === selectedIndex);
		});
		this.emitCreateDraft();
	}

	createQuestion(): void {
		if (this.createForm.controls.questionText.invalid) {
			this.createForm.controls.questionText.markAsTouched();
			return;
		}
		const rawOptions = this.getCreateOptionsRaw();
		const error = this.validateDraftOptions(rawOptions);
		if (error) {
			this.createForm.markAllAsTouched();
			this.showError(error);
			return;
		}

		if (this.isBusy()) return;
		this.isBusy.set(true);

		const questionText = (this.createForm.controls.questionText.value ?? '').trim();
		this.lessonService
			.createQuestion(this.subtopicId(), { questionText, options: rawOptions })
			.subscribe({
				next: (res) => {
					this.isBusy.set(false);
					this.questionChanged.emit(res.data);
					this.showSuccess(res.message || 'Questão criada com sucesso!');
				},
				error: (err: HttpErrorResponse) => {
					this.isBusy.set(false);
					this.showError(this.extractError(err, 'Erro ao criar questão.'));
				},
			});
	}

	onQuestionTextChange(value: string): void {
		this.questionTextEdit.set(value);
		const q = this.question();
		if (q) {
			this.draftChanged.emit({
				questionText: value,
				options: q.options.map((o) => ({
					id: o.id,
					optionText: this.optionEdits()[o.id] ?? o.optionText,
					isCorrect: o.isCorrect,
				})),
			});
		}
	}

	saveQuestionText(): void {
		const q = this.question();
		const text = this.questionTextEdit().trim();
		if (!q || !text || this.isBusy()) return;

		this.isBusy.set(true);
		this.lessonService.updateQuestion(this.subtopicId(), q.id, text).subscribe({
			next: (res) => {
				this.isBusy.set(false);
				this.questionChanged.emit(res.data);
				this.showSuccess(res.message || 'Enunciado atualizado!');
			},
			error: (err: HttpErrorResponse) => {
				this.isBusy.set(false);
				this.showError(this.extractError(err, 'Erro ao atualizar enunciado.'));
			},
		});
	}

	confirmDeleteQuestion(): void {
		const q = this.question();
		if (!q) return;
		this.confirmDialog.set({
			title: 'Excluir questão',
			message: 'Esta ação removerá a questão e todas as suas opções de resposta em cascata.',
			confirmLabel: 'Excluir questão',
			run: () => this.executeDeleteQuestion(q.id),
		});
	}

	getOptionDraftText(option: IAdminQuizOption): string {
		return this.optionEdits()[option.id] ?? option.optionText;
	}

	setOptionDraftText(optionId: number, value: string): void {
		this.optionEdits.update((curr) => ({ ...curr, [optionId]: value }));
	}

	saveOptionText(option: IAdminQuizOption): void {
		const q = this.question();
		const text = this.getOptionDraftText(option).trim();
		if (!q || !text || this.isBusy()) return;

		this.isBusy.set(true);
		this.lessonService
			.updateOption(this.subtopicId(), q.id, option.id, { optionText: text })
			.subscribe({
				next: (res) => {
					this.isBusy.set(false);
					const updatedOptions = q.options.map((o) => (o.id === option.id ? res.data : o));
					this.questionChanged.emit({ ...q, options: updatedOptions });
					this.showSuccess(res.message || 'Opção atualizada!');
				},
				error: (err: HttpErrorResponse) => {
					this.isBusy.set(false);
					this.showError(this.extractError(err, 'Erro ao atualizar opção.'));
				},
			});
	}

	markOptionAsCorrect(option: IAdminQuizOption): void {
		const q = this.question();
		if (!q || option.isCorrect || this.isBusy()) return;

		const previousCorrect = q.options.find((o) => o.isCorrect);
		this.isBusy.set(true);

		const update$ = previousCorrect
			? this.lessonService
					.updateOption(this.subtopicId(), q.id, previousCorrect.id, { isCorrect: false })
					.pipe(
						switchMap(() =>
							this.lessonService.updateOption(this.subtopicId(), q.id, option.id, {
								isCorrect: true,
							})
						)
					)
			: this.lessonService.updateOption(this.subtopicId(), q.id, option.id, { isCorrect: true });

		update$.subscribe({
			next: (res) => {
				this.isBusy.set(false);
				const updatedOptions = q.options.map((o) => {
					if (o.id === option.id) return res.data;
					if (previousCorrect && o.id === previousCorrect.id) {
						return { ...o, isCorrect: false };
					}
					return o;
				});
				this.questionChanged.emit({ ...q, options: updatedOptions });
				this.showSuccess('Opção correta atualizada!');
			},
			error: (err: HttpErrorResponse) => {
				this.isBusy.set(false);
				this.showError(this.extractError(err, 'Erro ao alterar opção correta.'));
			},
		});
	}

	addNewOption(): void {
		const q = this.question();
		const text = this.newOptionText().trim();
		if (!q || !text || this.isBusy()) return;

		this.isBusy.set(true);
		this.lessonService
			.createOption(this.subtopicId(), q.id, {
				optionText: text,
				isCorrect: this.newOptionCorrect(),
			})
			.subscribe({
				next: (res) => {
					this.isBusy.set(false);
					this.newOptionText.set('');
					this.newOptionCorrect.set(false);
					this.questionChanged.emit({ ...q, options: [...q.options, res.data] });
					this.showSuccess(res.message || 'Opção adicionada!');
				},
				error: (err: HttpErrorResponse) => {
					this.isBusy.set(false);
					this.showError(this.extractError(err, 'Erro ao adicionar opção.'));
				},
			});
	}

	confirmDeleteOption(option: IAdminQuizOption): void {
		const q = this.question();
		if (!q || q.options.length <= 2 || option.isCorrect) {
			this.showError(
				option.isCorrect
					? 'Defina outra opção como correta antes de excluir esta.'
					: 'A questão deve manter ao menos 2 opções.'
			);
			return;
		}
		this.confirmDialog.set({
			title: 'Excluir opção',
			message: `Deseja remover a opção "${option.optionText}"?`,
			confirmLabel: 'Excluir opção',
			run: () => this.executeDeleteOption(q, option.id),
		});
	}

	executeConfirmDialog(): void {
		const action = this.confirmDialog();
		if (action && !this.isBusy()) {
			action.run();
		}
	}

	cancelConfirmDialog(): void {
		if (!this.isBusy()) {
			this.confirmDialog.set(null);
		}
	}

	private executeDeleteQuestion(questionId: number): void {
		this.isBusy.set(true);
		this.lessonService.deleteQuestion(this.subtopicId(), questionId).subscribe({
			next: (res) => {
				this.isBusy.set(false);
				this.confirmDialog.set(null);
				this.questionChanged.emit(null);
				this.showSuccess(res.message || 'Questão excluída com sucesso!');
			},
			error: (err: HttpErrorResponse) => {
				this.isBusy.set(false);
				this.confirmDialog.set(null);
				this.showError(this.extractError(err, 'Erro ao excluir questão.'));
			},
		});
	}

	private executeDeleteOption(q: IAdminQuizQuestion, optionId: number): void {
		this.isBusy.set(true);
		this.lessonService.deleteOption(this.subtopicId(), q.id, optionId).subscribe({
			next: (res) => {
				this.isBusy.set(false);
				this.confirmDialog.set(null);
				this.questionChanged.emit({
					...q,
					options: q.options.filter((o) => o.id !== optionId),
				});
				this.showSuccess(res.message || 'Opção excluída!');
			},
			error: (err: HttpErrorResponse) => {
				this.isBusy.set(false);
				this.confirmDialog.set(null);
				this.showError(this.extractError(err, 'Erro ao excluir opção.'));
			},
		});
	}

	private buildOptionGroup(isCorrect: boolean) {
		return this.fb.group({
			optionText: ['', [Validators.required, Validators.maxLength(255)]],
			isCorrect: [isCorrect],
		});
	}

	private resetCreateForm(): void {
		this.optionsArray.clear();
		this.optionsArray.push(this.buildOptionGroup(true));
		this.optionsArray.push(this.buildOptionGroup(false));
		this.createForm.controls.questionText.reset('');
	}

	private getCreateOptionsRaw() {
		return this.optionsArray.controls.map((ctrl) => ({
			optionText: String(ctrl.get('optionText')?.value ?? '').trim(),
			isCorrect: Boolean(ctrl.get('isCorrect')?.value),
		}));
	}

	private validateDraftOptions(
		options: { optionText: string; isCorrect: boolean }[]
	): string | null {
		if (options.length < 2) {
			return 'A questão precisa ter ao menos 2 opções de resposta.';
		}
		if (options.some((o) => !o.optionText)) {
			return 'Preencha o texto de todas as opções.';
		}
		const unique = new Set(options.map((o) => o.optionText.toLowerCase()));
		if (unique.size !== options.length) {
			return 'Não são permitidas opções com texto duplicado.';
		}
		const correctCount = options.filter((o) => o.isCorrect).length;
		if (correctCount !== 1) {
			return 'Selecione exatamente uma opção correta.';
		}
		return null;
	}

	private emitCreateDraft(): void {
		this.draftVersion.update((v) => v + 1);
		const rawOptions = this.getCreateOptionsRaw();
		this.draftChanged.emit({
			questionText: String(this.createForm.controls.questionText.value ?? ''),
			options: rawOptions.map((o, idx) => ({
				id: idx + 1,
				optionText: o.optionText,
				isCorrect: o.isCorrect,
			})),
		});
	}

	private extractError(err: HttpErrorResponse, fallback: string): string {
		const body = err?.error as { message?: string } | undefined;
		return body?.message || fallback;
	}

	private showSuccess(message: string): void {
		this.snackBar.open(message, 'Fechar', { duration: 3000, panelClass: ['snack-success'] });
	}

	private showError(message: string): void {
		this.snackBar.open(message, 'Fechar', { duration: 4000 });
	}
}

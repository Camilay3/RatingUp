import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { IAdminChapter } from '../../../../interfaces/admin/IAdminChapter';
import {
	IAdminBoardContent,
	IAdminBoardContentPayload,
	IAdminLessonOverview,
	IAdminQuizQuestion,
} from '../../../../interfaces/admin/IAdminLessonContent';
import { IAdminSubtopic } from '../../../../interfaces/admin/IAdminSubtopic';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminLessonContentService } from '../../../../services/admin/admin-lesson-content.service';
import { AdminSubtopicService } from '../../../../services/admin/admin-subtopic.service';
import { AdminBoardEditorComponent } from './board-editor/admin-board-editor.component';
import { AdminLessonPreviewComponent } from './lesson-preview/admin-lesson-preview.component';
import {
	AdminQuizEditorComponent,
	QuizDraftPreview,
} from './quiz-editor/admin-quiz-editor.component';

@Component({
	selector: 'app-admin-lessons',
	imports: [
		FormsModule,
		RouterLink,
		AdminBoardEditorComponent,
		AdminQuizEditorComponent,
		AdminLessonPreviewComponent,
	],
	templateUrl: './admin-lessons.component.html',
	styleUrls: ['./admin-lessons.component.scss'],
})
export class AdminLessonsComponent implements OnInit {
	private readonly chapterService = inject(AdminChapterService);
	private readonly subtopicService = inject(AdminSubtopicService);
	private readonly lessonService = inject(AdminLessonContentService);
	private readonly route = inject(ActivatedRoute);
	private readonly snackBar = inject(MatSnackBar);

	readonly chapters = signal<IAdminChapter[]>([]);
	readonly subtopics = signal<IAdminSubtopic[]>([]);
	readonly selectedChapterId = signal<number | null>(null);
	readonly selectedSubtopicId = signal<number | null>(null);

	readonly lesson = signal<IAdminLessonOverview | null>(null);
	readonly activeTab = signal<'editor' | 'preview'>('editor');

	readonly textContent = signal('');
	readonly previewBoardDraft = signal<IAdminBoardContentPayload | null>(null);
	readonly previewQuizDraft = signal<QuizDraftPreview>({ questionText: '', options: [] });

	readonly isLoading = signal(true);
	readonly isLoadingLesson = signal(false);
	readonly isSavingText = signal(false);
	readonly loadError = signal<string | null>(null);

	ngOnInit(): void {
		const querySubtopicId = this.route.snapshot.queryParamMap.get('subtopicId');
		const requestedSubtopicId = querySubtopicId ? Number(querySubtopicId) : null;

		if (requestedSubtopicId) {
			this.loadFromRequestedSubtopic(requestedSubtopicId);
		} else {
			this.loadChapters();
		}
	}

	loadChapters(preferredChapterId?: number, preferredSubtopicId?: number): void {
		this.isLoading.set(true);
		this.loadError.set(null);

		this.chapterService.listChapters().subscribe({
			next: (res) => {
				const sorted = [...(res.data ?? [])].sort((a, b) => a.displayOrder - b.displayOrder);
				this.chapters.set(sorted);
				this.isLoading.set(false);

				if (sorted.length === 0) {
					this.selectedChapterId.set(null);
					this.subtopics.set([]);
					this.lesson.set(null);
					return;
				}

				const match = preferredChapterId ? sorted.find((c) => c.id === preferredChapterId) : null;
				const activeChapterId = match ? match.id : sorted[0].id;
				this.selectedChapterId.set(activeChapterId);
				this.loadSubtopics(activeChapterId, preferredSubtopicId);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractError(err, 'Não foi possível carregar os capítulos.');
				this.loadError.set(msg);
				this.isLoading.set(false);
				this.showError(msg);
			},
		});
	}

	onChapterChange(chapterId: number | string): void {
		const id = Number(chapterId);
		if (!id || id === this.selectedChapterId()) return;
		this.selectedChapterId.set(id);
		this.loadSubtopics(id);
	}

	onSubtopicChange(subtopicId: number | string): void {
		const id = Number(subtopicId);
		if (!id || id === this.selectedSubtopicId()) return;
		this.selectedSubtopicId.set(id);
		this.loadLesson(id);
	}

	saveTextContent(): void {
		const current = this.lesson();
		const trimmed = this.textContent().trim();
		if (!current || !trimmed || this.isSavingText()) return;

		this.isSavingText.set(true);
		this.lessonService.updateLessonTextContent(current.subtopicId, trimmed).subscribe({
			next: (res) => {
				this.isSavingText.set(false);
				this.applyLessonOverview(res.data);
				this.showSuccess(res.message || 'Conteúdo teórico atualizado com sucesso!');
			},
			error: (err: HttpErrorResponse) => {
				this.isSavingText.set(false);
				this.showError(this.extractError(err, 'Erro ao salvar conteúdo teórico.'));
			},
		});
	}

	onBoardChanged(board: IAdminBoardContent | null): void {
		this.lesson.update((curr) => (curr ? { ...curr, board } : curr));
		if (!board) {
			this.previewBoardDraft.set(null);
		}
	}

	onQuestionChanged(question: IAdminQuizQuestion | null): void {
		this.lesson.update((curr) => (curr ? { ...curr, question } : curr));
		if (!question) {
			this.previewQuizDraft.set({ questionText: '', options: [] });
		}
	}

	private loadFromRequestedSubtopic(subtopicId: number): void {
		this.isLoading.set(true);
		this.subtopicService.getSubtopicById(subtopicId).subscribe({
			next: (res) => {
				const subtopic = res.data;
				this.loadChapters(subtopic.chapterId, subtopic.id);
			},
			error: () => this.loadChapters(),
		});
	}

	private loadSubtopics(chapterId: number, preferredSubtopicId?: number): void {
		this.subtopicService.listSubtopics(chapterId).subscribe({
			next: (res) => {
				const sorted = [...(res.data ?? [])].sort((a, b) => a.displayOrder - b.displayOrder);
				this.subtopics.set(sorted);

				if (sorted.length === 0) {
					this.selectedSubtopicId.set(null);
					this.lesson.set(null);
					return;
				}

				const match = preferredSubtopicId
					? sorted.find((s) => s.id === preferredSubtopicId)
					: null;
				const activeSubtopicId = match ? match.id : sorted[0].id;
				this.selectedSubtopicId.set(activeSubtopicId);
				this.loadLesson(activeSubtopicId);
			},
			error: (err: HttpErrorResponse) => {
				this.showError(this.extractError(err, 'Não foi possível carregar os subtópicos.'));
			},
		});
	}

	private loadLesson(subtopicId: number): void {
		this.isLoadingLesson.set(true);
		this.loadError.set(null);

		this.lessonService.getLessonContent(subtopicId).subscribe({
			next: (res) => {
				this.applyLessonOverview(res.data);
				this.isLoadingLesson.set(false);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractError(err, 'Erro ao carregar conteúdo da lição.');
				this.loadError.set(msg);
				this.isLoadingLesson.set(false);
				this.showError(msg);
			},
		});
	}

	private applyLessonOverview(overview: IAdminLessonOverview): void {
		this.lesson.set(overview);
		this.textContent.set(overview.content ?? '');
		this.previewBoardDraft.set(
			overview.board
				? {
						initialFen: overview.board.initialFen,
						solutionMoves: overview.board.solutionMoves,
						opponentMoves: overview.board.opponentMoves,
						practiceExplanation: overview.board.practiceExplanation,
					}
				: null
		);
		this.previewQuizDraft.set(
			overview.question
				? {
						questionText: overview.question.questionText,
						options: overview.question.options.map((o) => ({
							id: o.id,
							optionText: o.optionText,
							isCorrect: o.isCorrect,
						})),
					}
				: { questionText: '', options: [] }
		);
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

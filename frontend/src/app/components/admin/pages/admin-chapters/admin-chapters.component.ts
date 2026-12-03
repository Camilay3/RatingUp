import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import {
	IAdminChapter,
	IAdminChapterCreatePayload,
} from '../../../../interfaces/admin/IAdminChapter';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminConfirmDialogComponent } from '../../shared/admin-confirm-dialog/admin-confirm-dialog.component';
import { AdminChapterModalComponent } from './chapter-modal/admin-chapter-modal.component';

@Component({
	selector: 'app-admin-chapters',
	imports: [FormsModule, RouterLink, AdminChapterModalComponent, AdminConfirmDialogComponent],
	templateUrl: './admin-chapters.component.html',
	styleUrls: ['./admin-chapters.component.scss'],
})
export class AdminChaptersComponent implements OnInit {
	private readonly adminChapterService = inject(AdminChapterService);
	private readonly snackBar = inject(MatSnackBar);

	readonly chapters = signal<IAdminChapter[]>([]);
	readonly isLoading = signal(true);
	readonly loadError = signal<string | null>(null);
	readonly isSaving = signal(false);
	readonly isReordering = signal(false);
	readonly searchTerm = signal('');

	readonly showFormModal = signal(false);
	readonly editingChapter = signal<IAdminChapter | null>(null);
	readonly chapterToDelete = signal<IAdminChapter | null>(null);

	readonly draggedChapterId = signal<number | null>(null);
	readonly dragOverChapterId = signal<number | null>(null);

	readonly totalSubtopics = computed(() =>
		this.chapters().reduce((acc, chapter) => acc + chapter.subtopicsCount, 0)
	);

	readonly filteredChapters = computed(() => {
		const term = this.searchTerm().trim().toLowerCase();
		if (!term) return this.chapters();

		return this.chapters().filter(
			(chapter) =>
				chapter.title.toLowerCase().includes(term) ||
				(chapter.description ?? '').toLowerCase().includes(term)
		);
	});

	readonly canReorder = computed(
		() => this.searchTerm().trim() === '' && !this.isReordering() && this.chapters().length > 1
	);

	readonly nextOrder = computed(() => this.chapters().length + 1);

	ngOnInit(): void {
		this.loadChapters();
	}

	loadChapters(): void {
		this.isLoading.set(true);
		this.loadError.set(null);

		this.adminChapterService.listChapters().subscribe({
			next: (res) => {
				const sorted = [...(res.data ?? [])].sort((a, b) => a.displayOrder - b.displayOrder);
				this.chapters.set(sorted);
				this.isLoading.set(false);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractErrorMessage(err, 'Não foi possível carregar os capítulos.');
				this.loadError.set(msg);
				this.isLoading.set(false);
				this.showError(msg);
			},
		});
	}

	openCreate(): void {
		this.editingChapter.set(null);
		this.showFormModal.set(true);
	}

	openEdit(chapter: IAdminChapter): void {
		this.editingChapter.set(chapter);
		this.showFormModal.set(true);
	}

	closeFormModal(): void {
		if (!this.isSaving()) {
			this.showFormModal.set(false);
			this.editingChapter.set(null);
		}
	}

	handleSaveChapter(payload: IAdminChapterCreatePayload): void {
		if (this.isSaving()) return;
		this.isSaving.set(true);

		const editing = this.editingChapter();
		const request$ = editing
			? this.adminChapterService.updateChapter(editing.id, payload)
			: this.adminChapterService.createChapter(payload);

		request$.subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.showFormModal.set(false);
				this.editingChapter.set(null);
				this.showSuccess(
					res.message || (editing ? 'Capítulo atualizado com sucesso!' : 'Capítulo criado com sucesso!')
				);
				this.loadChapters();
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				this.showError(this.extractErrorMessage(err, 'Não foi possível salvar o capítulo.'));
			},
		});
	}

	confirmDelete(chapter: IAdminChapter): void {
		if (chapter.subtopicsCount > 0) {
			this.showError('Não é possível excluir capítulos com subtópicos vinculados.');
			return;
		}
		this.chapterToDelete.set(chapter);
	}

	cancelDelete(): void {
		if (!this.isSaving()) {
			this.chapterToDelete.set(null);
		}
	}

	executeDelete(): void {
		const target = this.chapterToDelete();
		if (!target || this.isSaving()) return;

		this.isSaving.set(true);
		this.adminChapterService.deleteChapter(target.id).subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.chapterToDelete.set(null);
				this.showSuccess(res.message || 'Capítulo excluído com sucesso!');
				this.loadChapters();
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				this.chapterToDelete.set(null);
				this.showError(this.extractErrorMessage(err, 'Não foi possível excluir o capítulo.'));
			},
		});
	}

	onDragStart(chapterId: number, event?: DragEvent): void {
		if (!this.canReorder()) return;
		this.draggedChapterId.set(chapterId);
		if (event?.dataTransfer) {
			event.dataTransfer.effectAllowed = 'move';
			event.dataTransfer.setData('text/plain', String(chapterId));
		}
	}

	onDragOver(targetId: number, event?: DragEvent): void {
		if (!this.canReorder()) return;
		event?.preventDefault();
		if (this.draggedChapterId() !== targetId) {
			this.dragOverChapterId.set(targetId);
		}
	}

	onDrop(targetId: number, event?: DragEvent): void {
		event?.preventDefault();
		const sourceId = this.draggedChapterId();
		this.draggedChapterId.set(null);
		this.dragOverChapterId.set(null);

		if (!this.canReorder() || !sourceId || sourceId === targetId) return;
		this.reorderByMove(sourceId, targetId);
	}

	onDragEnd(): void {
		this.draggedChapterId.set(null);
		this.dragOverChapterId.set(null);
	}

	moveChapter(chapterId: number, direction: -1 | 1): void {
		if (!this.canReorder()) return;
		const list = [...this.chapters()];
		const index = list.findIndex((c) => c.id === chapterId);
		const targetIndex = index + direction;
		if (index < 0 || targetIndex < 0 || targetIndex >= list.length) return;

		const [moved] = list.splice(index, 1);
		list.splice(targetIndex, 0, moved);
		this.persistOrder(this.chapters(), this.renumber(list));
	}

	private reorderByMove(sourceId: number, targetId: number): void {
		const list = [...this.chapters()];
		const fromIndex = list.findIndex((c) => c.id === sourceId);
		const toIndex = list.findIndex((c) => c.id === targetId);
		if (fromIndex < 0 || toIndex < 0) return;

		const [moved] = list.splice(fromIndex, 1);
		list.splice(toIndex, 0, moved);
		this.persistOrder(this.chapters(), this.renumber(list));
	}

	private renumber(list: IAdminChapter[]): IAdminChapter[] {
		return list.map((chapter, index) => ({ ...chapter, displayOrder: index + 1 }));
	}

	private persistOrder(previous: IAdminChapter[], next: IAdminChapter[]): void {
		this.chapters.set(next);
		this.isReordering.set(true);

		this.adminChapterService.reorderChapters(next.map((c) => c.id)).subscribe({
			next: (res) => {
				if (res.data) {
					const sorted = [...res.data].sort((a, b) => a.displayOrder - b.displayOrder);
					this.chapters.set(sorted);
				}
				this.isReordering.set(false);
				this.showSuccess(res.message || 'Capítulos reordenados com sucesso!');
			},
			error: (err: HttpErrorResponse) => {
				this.chapters.set(previous);
				this.isReordering.set(false);
				this.showError(this.extractErrorMessage(err, 'Erro ao reordenar os capítulos.'));
			},
		});
	}

	private extractErrorMessage(err: HttpErrorResponse, fallback: string): string {
		const body = err?.error as { message?: string } | undefined;
		return body?.message || fallback;
	}

	private showSuccess(message: string): void {
		this.snackBar.open(message, 'Fechar', {
			duration: 3000,
			panelClass: ['snack-success'],
		});
	}

	private showError(message: string): void {
		this.snackBar.open(message, 'Fechar', { duration: 4000 });
	}
}

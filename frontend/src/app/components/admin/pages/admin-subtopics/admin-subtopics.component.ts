import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { IAdminChapter } from '../../../../interfaces/admin/IAdminChapter';
import {
	IAdminSubtopic,
	IAdminSubtopicCreatePayload,
	SubtopicType,
} from '../../../../interfaces/admin/IAdminSubtopic';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminSubtopicService } from '../../../../services/admin/admin-subtopic.service';
import { AdminConfirmDialogComponent } from '../../shared/admin-confirm-dialog/admin-confirm-dialog.component';
import { AdminSubtopicModalComponent } from './subtopic-modal/admin-subtopic-modal.component';

@Component({
	selector: 'app-admin-subtopics',
	imports: [FormsModule, RouterLink, AdminSubtopicModalComponent, AdminConfirmDialogComponent],
	templateUrl: './admin-subtopics.component.html',
	styleUrls: ['./admin-subtopics.component.scss'],
})
export class AdminSubtopicsComponent implements OnInit {
	private readonly adminSubtopicService = inject(AdminSubtopicService);
	private readonly adminChapterService = inject(AdminChapterService);
	private readonly route = inject(ActivatedRoute);
	private readonly snackBar = inject(MatSnackBar);

	readonly chapters = signal<IAdminChapter[]>([]);
	readonly selectedChapterId = signal<number | null>(null);
	readonly subtopics = signal<IAdminSubtopic[]>([]);

	readonly isLoadingChapters = signal(true);
	readonly isLoadingSubtopics = signal(false);
	readonly loadError = signal<string | null>(null);
	readonly isSaving = signal(false);
	readonly isReordering = signal(false);

	readonly searchTerm = signal('');
	readonly typeFilter = signal<'ALL' | SubtopicType>('ALL');

	readonly showFormModal = signal(false);
	readonly editingSubtopic = signal<IAdminSubtopic | null>(null);
	readonly subtopicToDelete = signal<IAdminSubtopic | null>(null);

	readonly draggedSubtopicId = signal<number | null>(null);
	readonly dragOverSubtopicId = signal<number | null>(null);

	readonly selectedChapter = computed(() => {
		const id = this.selectedChapterId();
		return this.chapters().find((chapter) => chapter.id === id) ?? null;
	});

	readonly summary = computed(() => {
		const list = this.subtopics();
		return {
			total: list.length,
			board: list.filter((s) => s.type === 'BOARD').length,
			multipleChoice: list.filter((s) => s.type === 'MULTIPLE_CHOICE').length,
		};
	});

	readonly filteredSubtopics = computed(() => {
		const term = this.searchTerm().trim().toLowerCase();
		const type = this.typeFilter();

		return this.subtopics().filter((subtopic) => {
			if (type !== 'ALL' && subtopic.type !== type) return false;
			if (term && !subtopic.title.toLowerCase().includes(term)) return false;
			return true;
		});
	});

	readonly canReorder = computed(
		() =>
			this.searchTerm().trim() === '' &&
			this.typeFilter() === 'ALL' &&
			!this.isReordering() &&
			this.subtopics().length > 1 &&
			this.selectedChapterId() !== null
	);

	readonly nextOrder = computed(() => this.subtopics().length + 1);

	ngOnInit(): void {
		this.loadChapters();
	}

	loadChapters(): void {
		this.isLoadingChapters.set(true);
		this.loadError.set(null);

		const paramId =
			this.route.snapshot.paramMap.get('chapterId') ??
			this.route.snapshot.queryParamMap.get('chapterId');
		const requestedId = paramId ? Number(paramId) : null;

		this.adminChapterService.listChapters().subscribe({
			next: (res) => {
				const sorted = [...(res.data ?? [])].sort((a, b) => a.displayOrder - b.displayOrder);
				this.chapters.set(sorted);
				this.isLoadingChapters.set(false);

				if (sorted.length === 0) {
					this.selectedChapterId.set(null);
					this.subtopics.set([]);
					return;
				}

				const match = requestedId ? sorted.find((c) => c.id === requestedId) : null;
				const activeId = match ? match.id : sorted[0].id;
				this.selectedChapterId.set(activeId);
				this.loadSubtopics(activeId);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractErrorMessage(err, 'Não foi possível carregar os capítulos.');
				this.loadError.set(msg);
				this.isLoadingChapters.set(false);
				this.showError(msg);
			},
		});
	}

	onChapterChange(chapterId: number | string): void {
		const id = Number(chapterId);
		if (!id || id === this.selectedChapterId()) return;
		this.selectedChapterId.set(id);
		this.searchTerm.set('');
		this.typeFilter.set('ALL');
		this.loadSubtopics(id);
	}

	loadSubtopics(chapterId = this.selectedChapterId()): void {
		if (!chapterId) return;
		this.isLoadingSubtopics.set(true);
		this.loadError.set(null);

		this.adminSubtopicService.listSubtopics(chapterId).subscribe({
			next: (res) => {
				const sorted = [...(res.data ?? [])].sort((a, b) => a.displayOrder - b.displayOrder);
				this.subtopics.set(sorted);
				this.isLoadingSubtopics.set(false);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractErrorMessage(err, 'Não foi possível carregar os subtópicos.');
				this.loadError.set(msg);
				this.isLoadingSubtopics.set(false);
				this.showError(msg);
			},
		});
	}

	openCreate(): void {
		if (!this.selectedChapterId()) return;
		this.editingSubtopic.set(null);
		this.showFormModal.set(true);
	}

	openEdit(subtopic: IAdminSubtopic): void {
		this.editingSubtopic.set(subtopic);
		this.showFormModal.set(true);
	}

	closeFormModal(): void {
		if (!this.isSaving()) {
			this.showFormModal.set(false);
			this.editingSubtopic.set(null);
		}
	}

	handleSaveSubtopic(payload: IAdminSubtopicCreatePayload): void {
		if (this.isSaving()) return;
		this.isSaving.set(true);

		const editing = this.editingSubtopic();
		const request$ = editing
			? this.adminSubtopicService.updateSubtopic(editing.id, payload)
			: this.adminSubtopicService.createSubtopic(payload);

		request$.subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.showFormModal.set(false);
				this.editingSubtopic.set(null);
				this.showSuccess(
					res.message ||
						(editing ? 'Subtópico atualizado com sucesso!' : 'Subtópico criado com sucesso!')
				);
				if (payload.chapterId !== this.selectedChapterId()) {
					this.selectedChapterId.set(payload.chapterId);
				}
				this.loadSubtopics(this.selectedChapterId());
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				this.showError(this.extractErrorMessage(err, 'Não foi possível salvar o subtópico.'));
			},
		});
	}

	confirmDelete(subtopic: IAdminSubtopic): void {
		this.subtopicToDelete.set(subtopic);
	}

	cancelDelete(): void {
		if (!this.isSaving()) {
			this.subtopicToDelete.set(null);
		}
	}

	executeDelete(): void {
		const target = this.subtopicToDelete();
		if (!target || this.isSaving()) return;

		this.isSaving.set(true);
		this.adminSubtopicService.deleteSubtopic(target.id).subscribe({
			next: (res) => {
				this.isSaving.set(false);
				this.subtopicToDelete.set(null);
				this.showSuccess(res.message || 'Subtópico excluído com sucesso!');
				this.loadSubtopics();
			},
			error: (err: HttpErrorResponse) => {
				this.isSaving.set(false);
				this.subtopicToDelete.set(null);
				this.showError(this.extractErrorMessage(err, 'Não foi possível excluir o subtópico.'));
			},
		});
	}

	onDragStart(subtopicId: number, event?: DragEvent): void {
		if (!this.canReorder()) return;
		this.draggedSubtopicId.set(subtopicId);
		if (event?.dataTransfer) {
			event.dataTransfer.effectAllowed = 'move';
			event.dataTransfer.setData('text/plain', String(subtopicId));
		}
	}

	onDragOver(targetId: number, event?: DragEvent): void {
		if (!this.canReorder()) return;
		event?.preventDefault();
		if (this.draggedSubtopicId() !== targetId) {
			this.dragOverSubtopicId.set(targetId);
		}
	}

	onDrop(targetId: number, event?: DragEvent): void {
		event?.preventDefault();
		const sourceId = this.draggedSubtopicId();
		this.draggedSubtopicId.set(null);
		this.dragOverSubtopicId.set(null);

		if (!this.canReorder() || !sourceId || sourceId === targetId) return;
		this.reorderByMove(sourceId, targetId);
	}

	onDragEnd(): void {
		this.draggedSubtopicId.set(null);
		this.dragOverSubtopicId.set(null);
	}

	moveSubtopic(subtopicId: number, direction: -1 | 1): void {
		if (!this.canReorder()) return;
		const list = [...this.subtopics()];
		const index = list.findIndex((s) => s.id === subtopicId);
		const targetIndex = index + direction;
		if (index < 0 || targetIndex < 0 || targetIndex >= list.length) return;

		const [moved] = list.splice(index, 1);
		list.splice(targetIndex, 0, moved);
		this.persistOrder(this.subtopics(), this.renumber(list));
	}

	typeLabel(type: SubtopicType): string {
		return type === 'BOARD' ? 'Tabuleiro' : 'Múltipla Escolha';
	}

	private reorderByMove(sourceId: number, targetId: number): void {
		const list = [...this.subtopics()];
		const fromIndex = list.findIndex((s) => s.id === sourceId);
		const toIndex = list.findIndex((s) => s.id === targetId);
		if (fromIndex < 0 || toIndex < 0) return;

		const [moved] = list.splice(fromIndex, 1);
		list.splice(toIndex, 0, moved);
		this.persistOrder(this.subtopics(), this.renumber(list));
	}

	private renumber(list: IAdminSubtopic[]): IAdminSubtopic[] {
		return list.map((subtopic, index) => ({ ...subtopic, displayOrder: index + 1 }));
	}

	private persistOrder(previous: IAdminSubtopic[], next: IAdminSubtopic[]): void {
		const chapterId = this.selectedChapterId();
		if (!chapterId) return;

		this.subtopics.set(next);
		this.isReordering.set(true);

		this.adminSubtopicService.reorderSubtopics(chapterId, next.map((s) => s.id)).subscribe({
			next: (res) => {
				if (res.data) {
					const sorted = [...res.data].sort((a, b) => a.displayOrder - b.displayOrder);
					this.subtopics.set(sorted);
				}
				this.isReordering.set(false);
				this.showSuccess(res.message || 'Subtópicos reordenados com sucesso!');
			},
			error: (err: HttpErrorResponse) => {
				this.subtopics.set(previous);
				this.isReordering.set(false);
				this.showError(this.extractErrorMessage(err, 'Erro ao reordenar os subtópicos.'));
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

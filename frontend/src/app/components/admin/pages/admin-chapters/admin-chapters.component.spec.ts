import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { IAdminChapter } from '../../../../interfaces/admin/IAdminChapter';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminChaptersComponent } from './admin-chapters.component';

describe('AdminChaptersComponent', () => {
	let adminChapterService: Record<string, jest.Mock>;
	let snackBar: { open: jest.Mock };
	let component: AdminChaptersComponent;

	const mockChapters: IAdminChapter[] = [
		{
			id: 1,
			title: 'Introdução ao Xadrez',
			description: 'Regras iniciais',
			displayOrder: 1,
			subtopicsCount: 4,
		},
		{
			id: 2,
			title: 'Finais Elementares',
			description: 'Rei e Dama vs Rei',
			displayOrder: 2,
			subtopicsCount: 0,
		},
	];

	beforeEach(() => {
		adminChapterService = {
			listChapters: jest.fn().mockReturnValue(of({ status: true, message: 'ok', data: mockChapters })),
			createChapter: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Capítulo criado com sucesso',
					data: { id: 3, title: 'Tática', description: null, displayOrder: 3, subtopicsCount: 0 },
				})
			),
			updateChapter: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Capítulo atualizado com sucesso',
					data: { ...mockChapters[0], title: 'Introdução Atualizada' },
				})
			),
			deleteChapter: jest.fn().mockReturnValue(
				of({ status: true, message: 'Capítulo excluído com sucesso', data: null })
			),
			reorderChapters: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Capítulos reordenados com sucesso',
					data: [
						{ ...mockChapters[1], displayOrder: 1 },
						{ ...mockChapters[0], displayOrder: 2 },
					],
				})
			),
		};

		snackBar = { open: jest.fn() };

		TestBed.configureTestingModule({
			imports: [AdminChaptersComponent],
			providers: [
				provideRouter([]),
				{ provide: AdminChapterService, useValue: adminChapterService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		const fixture = TestBed.createComponent(AdminChaptersComponent);
		component = fixture.componentInstance;
		fixture.detectChanges();
	});

	it('loads chapters sorted by displayOrder and calculates total subtopics', () => {
		expect(component.chapters()).toHaveLength(2);
		expect(component.totalSubtopics()).toBe(4);
		expect(component.isLoading()).toBe(false);
	});

	it('sets error state when loading fails', () => {
		adminChapterService['listChapters'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Erro de conexão' } }))
		);

		component.loadChapters();

		expect(component.loadError()).toBe('Erro de conexão');
		expect(component.isLoading()).toBe(false);
	});

	it('filters chapters and disables reordering while search is active', () => {
		expect(component.canReorder()).toBe(true);

		component.searchTerm.set('Finais');
		expect(component.filteredChapters().map((c) => c.id)).toEqual([2]);
		expect(component.canReorder()).toBe(false);
	});

	it('creates and updates a chapter via modal save handler', () => {
		component.openCreate();
		component.handleSaveChapter({ title: 'Tática', description: '', displayOrder: null });
		expect(adminChapterService['createChapter']).toHaveBeenCalledWith({
			title: 'Tática',
			description: '',
			displayOrder: null,
		});

		component.openEdit(mockChapters[0]);
		component.handleSaveChapter({ title: 'Introdução Atualizada', description: 'Nova', displayOrder: 1 });
		expect(adminChapterService['updateChapter']).toHaveBeenCalledWith(1, expect.objectContaining({
			title: 'Introdução Atualizada',
		}));
	});

	it('blocks deletion when chapter has subtopics and confirms deletion when empty', () => {
		component.confirmDelete(mockChapters[0]);
		expect(component.chapterToDelete()).toBeNull();
		expect(snackBar.open).toHaveBeenCalled();

		component.confirmDelete(mockChapters[1]);
		expect(component.chapterToDelete()?.id).toBe(2);
		component.executeDelete();
		expect(adminChapterService['deleteChapter']).toHaveBeenCalledWith(2);
	});

	it('reorders chapters via drag-and-drop and arrow controls', () => {
		component.onDragStart(2);
		component.onDrop(1);

		expect(adminChapterService['reorderChapters']).toHaveBeenCalledWith([2, 1]);
		expect(component.chapters().map((c) => c.id)).toEqual([2, 1]);

		component.moveChapter(1, -1);
		expect(adminChapterService['reorderChapters']).toHaveBeenCalledWith([1, 2]);
	});

	it('rolls back order when reorder API fails', () => {
		adminChapterService['reorderChapters'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Falha ao reordenar' } }))
		);

		component.onDragStart(2);
		component.onDrop(1);

		expect(component.chapters().map((c) => c.id)).toEqual([1, 2]);
		expect(snackBar.open).toHaveBeenCalledWith('Falha ao reordenar', 'Fechar', { duration: 4000 });
	});

	it('covers description search, modal/delete guards, error fallbacks, and drag edge cases', () => {
		expect(component.nextOrder()).toBe(3);

		component.chapters.set([
			mockChapters[0],
			{ ...mockChapters[1], description: null },
		]);
		component.searchTerm.set('iniciais');
		expect(component.filteredChapters().map((c) => c.id)).toEqual([1]);
		component.searchTerm.set('');

		// Guards quando isSaving está true
		component.isSaving.set(true);
		component.closeFormModal();
		component.cancelDelete();
		component.handleSaveChapter({ title: 'X', description: '', displayOrder: null });
		component.executeDelete();
		component.isSaving.set(false);

		component.openCreate();
		component.closeFormModal();
		expect(component.showFormModal()).toBe(false);

		adminChapterService['createChapter'].mockReturnValueOnce(
			of({ status: true, message: '', data: mockChapters[0] })
		);
		component.handleSaveChapter({ title: 'Novo', description: '', displayOrder: null });
		expect(snackBar.open).toHaveBeenCalledWith(
			'Capítulo criado com sucesso!',
			'Fechar',
			expect.any(Object)
		);

		adminChapterService['createChapter'].mockReturnValueOnce(throwError(() => ({})));
		component.handleSaveChapter({ title: 'Erro', description: '', displayOrder: null });
		expect(snackBar.open).toHaveBeenCalledWith(
			'Não foi possível salvar o capítulo.',
			'Fechar',
			{ duration: 4000 }
		);

		// Exclusão sem alvo, cancelar e erro
		component.executeDelete();
		component.confirmDelete(mockChapters[1]);
		component.cancelDelete();
		expect(component.chapterToDelete()).toBeNull();

		component.confirmDelete(mockChapters[1]);
		adminChapterService['deleteChapter'].mockReturnValueOnce(throwError(() => ({})));
		component.executeDelete();
		expect(snackBar.open).toHaveBeenCalledWith(
			'Não foi possível excluir o capítulo.',
			'Fechar',
			{ duration: 4000 }
		);

		// Drag events e moveChapter limites
		const dragEvent = {
			preventDefault: jest.fn(),
			dataTransfer: { effectAllowed: '', setData: jest.fn() },
		} as unknown as DragEvent;
		component.onDragStart(1, dragEvent);
		component.onDragOver(2, dragEvent);
		expect(component.dragOverChapterId()).toBe(2);
		component.onDragEnd();
		expect(component.draggedChapterId()).toBeNull();

		component.onDragStart(1);
		component.onDrop(1, dragEvent);
		component.moveChapter(1, -1);
		component.moveChapter(2, 1);

		component.searchTerm.set('Filtro');
		component.onDragStart(1);
		component.onDragOver(2);
		component.onDrop(2, dragEvent);
		component.moveChapter(1, 1);
	});
});

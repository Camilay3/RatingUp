import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { IAdminChapter } from '../../../../interfaces/admin/IAdminChapter';
import { IAdminSubtopic } from '../../../../interfaces/admin/IAdminSubtopic';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminSubtopicService } from '../../../../services/admin/admin-subtopic.service';
import { AdminSubtopicsComponent } from './admin-subtopics.component';

describe('AdminSubtopicsComponent', () => {
	let adminChapterService: { listChapters: jest.Mock };
	let adminSubtopicService: Record<string, jest.Mock>;
	let snackBar: { open: jest.Mock };
	let component: AdminSubtopicsComponent;

	const mockChapters: IAdminChapter[] = [
		{ id: 1, title: 'Introdução ao Xadrez', description: null, displayOrder: 1, subtopicsCount: 1 },
		{ id: 2, title: 'Movimento das Peças', description: null, displayOrder: 2, subtopicsCount: 2 },
	];

	const chapter2Subtopics: IAdminSubtopic[] = [
		{
			id: 10,
			chapterId: 2,
			chapterTitle: 'Movimento das Peças',
			title: 'Movimento do Peão',
			type: 'BOARD',
			displayOrder: 1,
			content: null,
			practiceExplanation: null,
		},
		{
			id: 20,
			chapterId: 2,
			chapterTitle: 'Movimento das Peças',
			title: 'Quiz das Peças',
			type: 'MULTIPLE_CHOICE',
			displayOrder: 2,
			content: null,
			practiceExplanation: null,
		},
	];

	beforeEach(() => {
		adminChapterService = {
			listChapters: jest.fn().mockReturnValue(of({ status: true, message: 'ok', data: mockChapters })),
		};

		adminSubtopicService = {
			listSubtopics: jest.fn().mockImplementation((chapterId: number) =>
				of({
					status: true,
					message: 'ok',
					data: chapterId === 2 ? chapter2Subtopics : [
						{
							id: 1,
							chapterId: 1,
							chapterTitle: 'Introdução ao Xadrez',
							title: 'O que é xadrez',
							type: 'MULTIPLE_CHOICE',
							displayOrder: 1,
							content: null,
							practiceExplanation: null,
						},
					],
				})
			),
			createSubtopic: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Subtópico criado com sucesso',
					data: { ...chapter2Subtopics[0], id: 30, title: 'Movimento do Cavalo', displayOrder: 3 },
				})
			),
			updateSubtopic: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Subtópico atualizado com sucesso',
					data: { ...chapter2Subtopics[0], type: 'MULTIPLE_CHOICE' },
				})
			),
			deleteSubtopic: jest.fn().mockReturnValue(
				of({ status: true, message: 'Subtópico excluído com sucesso', data: null })
			),
			reorderSubtopics: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Subtópicos reordenados com sucesso',
					data: [
						{ ...chapter2Subtopics[1], displayOrder: 1 },
						{ ...chapter2Subtopics[0], displayOrder: 2 },
					],
				})
			),
		};

		snackBar = { open: jest.fn() };

		TestBed.configureTestingModule({
			imports: [AdminSubtopicsComponent],
			providers: [
				provideRouter([]),
				{
					provide: ActivatedRoute,
					useValue: {
						snapshot: {
							paramMap: convertToParamMap({ chapterId: '2' }),
							queryParamMap: convertToParamMap({}),
						},
					},
				},
				{ provide: AdminChapterService, useValue: adminChapterService },
				{ provide: AdminSubtopicService, useValue: adminSubtopicService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		const fixture = TestBed.createComponent(AdminSubtopicsComponent);
		component = fixture.componentInstance;
		fixture.detectChanges();
	});

	it('selects chapter from route param and loads its subtopics', () => {
		expect(component.selectedChapterId()).toBe(2);
		expect(component.selectedChapter()?.title).toBe('Movimento das Peças');
		expect(adminSubtopicService['listSubtopics']).toHaveBeenCalledWith(2);
		expect(component.summary()).toEqual({ total: 2, board: 1, multipleChoice: 1 });
	});

	it('changes chapter and resets active filters', () => {
		component.searchTerm.set('Peão');
		component.typeFilter.set('BOARD');

		component.onChapterChange(1);

		expect(component.selectedChapterId()).toBe(1);
		expect(component.searchTerm()).toBe('');
		expect(component.typeFilter()).toBe('ALL');
		expect(adminSubtopicService['listSubtopics']).toHaveBeenCalledWith(1);
	});

	it('filters by title/type and disables reordering while filtered', () => {
		expect(component.canReorder()).toBe(true);

		component.typeFilter.set('BOARD');
		expect(component.filteredSubtopics().map((s) => s.id)).toEqual([10]);
		expect(component.canReorder()).toBe(false);
	});

	it('creates and updates a subtopic via modal handler', () => {
		component.openCreate();
		component.handleSaveSubtopic({
			chapterId: 2,
			title: 'Movimento do Cavalo',
			type: 'BOARD',
			displayOrder: null,
		});
		expect(adminSubtopicService['createSubtopic']).toHaveBeenCalledWith({
			chapterId: 2,
			title: 'Movimento do Cavalo',
			type: 'BOARD',
			displayOrder: null,
		});

		component.openEdit(chapter2Subtopics[0]);
		component.handleSaveSubtopic({
			chapterId: 2,
			title: 'Movimento do Peão',
			type: 'MULTIPLE_CHOICE',
			displayOrder: 1,
		});
		expect(adminSubtopicService['updateSubtopic']).toHaveBeenCalledWith(10, expect.objectContaining({
			type: 'MULTIPLE_CHOICE',
		}));
	});

	it('confirms and deletes a subtopic', () => {
		component.confirmDelete(chapter2Subtopics[0]);
		expect(adminSubtopicService['deleteSubtopic']).not.toHaveBeenCalled();

		component.executeDelete();
		expect(adminSubtopicService['deleteSubtopic']).toHaveBeenCalledWith(10);
	});

	it('reorders subtopics via drag-and-drop and rolls back on error', () => {
		component.onDragStart(20);
		component.onDrop(10);

		expect(adminSubtopicService['reorderSubtopics']).toHaveBeenCalledWith(2, [20, 10]);
		expect(component.subtopics().map((s) => s.id)).toEqual([20, 10]);

		adminSubtopicService['reorderSubtopics'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Erro ao reordenar' } }))
		);

		component.moveSubtopic(10, -1);
		expect(component.subtopics().map((s) => s.id)).toEqual([20, 10]);
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao reordenar', 'Fechar', { duration: 4000 });
	});

	it('covers empty lists, API error branches, modal/delete guards, and drag edge cases', () => {
		expect(component.nextOrder()).toBe(3);
		expect(component.typeLabel('BOARD')).toBe('Tabuleiro');
		expect(component.typeLabel('MULTIPLE_CHOICE')).toBe('Múltipla Escolha');

		// Filtro por searchTerm
		component.searchTerm.set('Quiz');
		expect(component.filteredSubtopics().map((s) => s.id)).toEqual([20]);
		component.searchTerm.set('');

		// Mudança de capítulo inválida ou igual
		component.onChapterChange(2);
		component.onChapterChange(0);

		// Capítulos vazios e erro em loadChapters
		adminChapterService['listChapters'].mockReturnValueOnce(of({ status: true, message: 'ok', data: [] }));
		component.loadChapters();
		expect(component.selectedChapterId()).toBeNull();
		expect(component.subtopics()).toEqual([]);
		component.openCreate();
		component.loadSubtopics();

		adminChapterService['listChapters'].mockReturnValueOnce(throwError(() => ({})));
		component.loadChapters();
		expect(component.loadError()).toBe('Não foi possível carregar os capítulos.');

		// Erro em loadSubtopics
		adminSubtopicService['listSubtopics'].mockReturnValueOnce(throwError(() => ({})));
		component.loadSubtopics(2);
		expect(component.loadError()).toBe('Não foi possível carregar os subtópicos.');

		// Modal guards e mudança de capítulo ao salvar
		component.isSaving.set(true);
		component.closeFormModal();
		component.cancelDelete();
		component.handleSaveSubtopic({ chapterId: 2, title: 'X', type: 'BOARD', displayOrder: null });
		component.executeDelete();
		component.isSaving.set(false);

		component.openCreate();
		component.closeFormModal();
		expect(component.showFormModal()).toBe(false);

		component.selectedChapterId.set(2);
		adminSubtopicService['createSubtopic'].mockReturnValueOnce(
			of({ status: true, message: '', data: chapter2Subtopics[0] })
		);
		component.handleSaveSubtopic({ chapterId: 1, title: 'Movido', type: 'BOARD', displayOrder: null });
		expect(component.selectedChapterId()).toBe(1);

		adminSubtopicService['createSubtopic'].mockReturnValueOnce(throwError(() => ({})));
		component.handleSaveSubtopic({ chapterId: 1, title: 'Erro', type: 'BOARD', displayOrder: null });
		expect(snackBar.open).toHaveBeenCalledWith(
			'Não foi possível salvar o subtópico.',
			'Fechar',
			{ duration: 4000 }
		);

		// Exclusão guards e erro
		component.executeDelete();
		component.confirmDelete(chapter2Subtopics[0]);
		component.cancelDelete();
		expect(component.subtopicToDelete()).toBeNull();

		component.confirmDelete(chapter2Subtopics[0]);
		adminSubtopicService['deleteSubtopic'].mockReturnValueOnce(throwError(() => ({})));
		component.executeDelete();
		expect(snackBar.open).toHaveBeenCalledWith(
			'Não foi possível excluir o subtópico.',
			'Fechar',
			{ duration: 4000 }
		);

		// Drag events e moveSubtopic fora dos limites
		component.onChapterChange(2);
		const dragEvent = {
			preventDefault: jest.fn(),
			dataTransfer: { effectAllowed: '', setData: jest.fn() },
		} as unknown as DragEvent;
		component.onDragStart(10, dragEvent);
		component.onDragOver(20, dragEvent);
		expect(component.dragOverSubtopicId()).toBe(20);
		component.onDragEnd();
		expect(component.draggedSubtopicId()).toBeNull();

		component.onDragStart(10);
		component.onDrop(10, dragEvent);
		component.moveSubtopic(10, -1);
		component.moveSubtopic(20, 1);

		component.typeFilter.set('BOARD');
		component.onDragStart(10);
		component.onDragOver(20);
		component.onDrop(20, dragEvent);
		component.moveSubtopic(10, 1);
	});
});

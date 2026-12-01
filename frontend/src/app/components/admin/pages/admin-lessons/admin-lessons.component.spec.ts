jest.mock('chessground', () => ({
	Chessground: jest.fn(() => ({
		set: jest.fn(),
		move: jest.fn(),
		getFen: jest.fn().mockReturnValue('rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR'),
		destroy: jest.fn(),
	})),
}));

import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { IAdminLessonOverview } from '../../../../interfaces/admin/IAdminLessonContent';
import { AdminChapterService } from '../../../../services/admin/admin-chapter.service';
import { AdminLessonContentService } from '../../../../services/admin/admin-lesson-content.service';
import { AdminSubtopicService } from '../../../../services/admin/admin-subtopic.service';
import { AdminLessonsComponent } from './admin-lessons.component';

describe('AdminLessonsComponent', () => {
	let chapterService: { listChapters: jest.Mock };
	let subtopicService: { listSubtopics: jest.Mock; getSubtopicById: jest.Mock };
	let lessonService: { getLessonContent: jest.Mock; updateLessonTextContent: jest.Mock };
	let snackBar: { open: jest.Mock };

	const boardOverview: IAdminLessonOverview = {
		subtopicId: 10,
		title: 'Movimento do peão',
		type: 'BOARD',
		content: '<p>Teoria peão</p>',
		board: {
			subtopicId: 10,
			initialFen: '7k/8/8/8/3P4/8/8/K7 w - - 0 1',
			solutionMoves: 'd4d5',
			opponentMoves: null,
			practiceExplanation: 'Avance o peão',
		},
		question: null,
	};

	const quizOverview: IAdminLessonOverview = {
		subtopicId: 20,
		title: 'Objetivo do jogo',
		type: 'MULTIPLE_CHOICE',
		content: '<p>Teoria objetivo</p>',
		board: null,
		question: {
			id: 100,
			subtopicId: 20,
			questionText: 'Qual o objetivo?',
			options: [
				{ id: 1, questionId: 100, optionText: 'Xeque-mate', isCorrect: true },
				{ id: 2, questionId: 100, optionText: 'Empate', isCorrect: false },
			],
		},
	};

	function createComponent(querySubtopicId?: string) {
		chapterService = {
			listChapters: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'ok',
					data: [{ id: 1, title: 'Capítulo 1', description: null, displayOrder: 1, subtopicsCount: 2 }],
				})
			),
		};

		subtopicService = {
			getSubtopicById: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'ok',
					data: {
						id: 20,
						chapterId: 1,
						chapterTitle: 'Capítulo 1',
						title: 'Objetivo do jogo',
						type: 'MULTIPLE_CHOICE',
						displayOrder: 2,
						content: null,
						practiceExplanation: null,
					},
				})
			),
			listSubtopics: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'ok',
					data: [
						{
							id: 10,
							chapterId: 1,
							chapterTitle: 'Capítulo 1',
							title: 'Movimento do peão',
							type: 'BOARD',
							displayOrder: 1,
							content: null,
							practiceExplanation: null,
						},
						{
							id: 20,
							chapterId: 1,
							chapterTitle: 'Capítulo 1',
							title: 'Objetivo do jogo',
							type: 'MULTIPLE_CHOICE',
							displayOrder: 2,
							content: null,
							practiceExplanation: null,
						},
					],
				})
			),
		};

		lessonService = {
			getLessonContent: jest
				.fn()
				.mockImplementation((id: number) =>
					of({ status: true, message: 'ok', data: id === 20 ? quizOverview : boardOverview })
				),
			updateLessonTextContent: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Conteúdo teórico atualizado com sucesso!',
					data: { ...boardOverview, content: '<p>Atualizado</p>' },
				})
			),
		};

		snackBar = { open: jest.fn() };

		TestBed.resetTestingModule();
		TestBed.configureTestingModule({
			imports: [AdminLessonsComponent],
			providers: [
				provideRouter([]),
				{
					provide: ActivatedRoute,
					useValue: {
						snapshot: {
							queryParamMap: convertToParamMap(querySubtopicId ? { subtopicId: querySubtopicId } : {}),
						},
					},
				},
				{ provide: AdminChapterService, useValue: chapterService },
				{ provide: AdminSubtopicService, useValue: subtopicService },
				{ provide: AdminLessonContentService, useValue: lessonService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		const fixture = TestBed.createComponent(AdminLessonsComponent);
		fixture.detectChanges();
		return fixture;
	}

	it('renders board editor for BOARD subtopics and switches to student preview', () => {
		const fixture = createComponent();
		const el: HTMLElement = fixture.nativeElement;

		expect(fixture.componentInstance.lesson()?.type).toBe('BOARD');
		expect(el.querySelector('app-admin-board-editor')).not.toBeNull();
		expect(el.querySelector('app-admin-quiz-editor')).toBeNull();

		fixture.componentInstance.activeTab.set('preview');
		fixture.detectChanges();

		expect(el.querySelector('app-admin-lesson-preview')).not.toBeNull();
	});

	it('loads requested subtopic from query params and renders quiz editor for MULTIPLE_CHOICE', () => {
		const fixture = createComponent('20');
		const el: HTMLElement = fixture.nativeElement;

		expect(subtopicService.getSubtopicById).toHaveBeenCalledWith(20);
		expect(fixture.componentInstance.lesson()?.type).toBe('MULTIPLE_CHOICE');
		expect(el.querySelector('app-admin-quiz-editor')).not.toBeNull();
	});

	it('saves theoretical content', () => {
		const fixture = createComponent();
		const component = fixture.componentInstance;

		component.textContent.set('<p>Atualizado</p>');
		component.saveTextContent();

		expect(lessonService.updateLessonTextContent).toHaveBeenCalledWith(10, '<p>Atualizado</p>');
		expect(snackBar.open).toHaveBeenCalled();
	});

	it('handles chapter/subtopic switches, draft updates, empty lists, and API error paths', () => {
		const fixture = createComponent();
		const component = fixture.componentInstance;

		// Trocas inválidas/iguais e válidas
		component.onChapterChange(1);
		component.onChapterChange(0);
		component.onSubtopicChange(10);
		component.onSubtopicChange(0);
		component.onSubtopicChange(20);
		expect(lessonService.getLessonContent).toHaveBeenCalledWith(20);

		chapterService.listChapters.mockReturnValueOnce(
			of({
				status: true,
				message: 'ok',
				data: [
					{ id: 1, title: 'Cap 1', description: null, displayOrder: 1, subtopicsCount: 1 },
					{ id: 2, title: 'Cap 2', description: null, displayOrder: 2, subtopicsCount: 0 },
				],
			})
		);
		component.loadChapters();
		component.onChapterChange(2);
		expect(subtopicService.listSubtopics).toHaveBeenCalledWith(2);

		// onBoardChanged / onQuestionChanged com null
		component.onBoardChanged(boardOverview.board);
		component.onBoardChanged(null);
		expect(component.previewBoardDraft()).toBeNull();

		component.onQuestionChanged(quizOverview.question);
		component.onQuestionChanged(null);
		expect(component.previewQuizDraft()).toEqual({ questionText: '', options: [] });

		// saveTextContent guarda vazio/busy e erro
		component.textContent.set('   ');
		component.saveTextContent();
		component.textContent.set('<p>Texto</p>');
		component.lesson.set(boardOverview);
		lessonService.updateLessonTextContent.mockReturnValueOnce(throwError(() => ({})));
		component.saveTextContent();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao salvar conteúdo teórico.', 'Fechar', {
			duration: 4000,
		});

		// Erros em subtópicos, lição e capítulos
		subtopicService.listSubtopics.mockReturnValueOnce(of({ status: true, message: 'ok', data: [] }));
		component.loadChapters();
		expect(component.selectedSubtopicId()).toBeNull();

		subtopicService.listSubtopics.mockReturnValueOnce(throwError(() => ({})));
		component.loadChapters();
		expect(snackBar.open).toHaveBeenCalledWith(
			'Não foi possível carregar os subtópicos.',
			'Fechar',
			{ duration: 4000 }
		);

		lessonService.getLessonContent.mockReturnValueOnce(throwError(() => ({})));
		component.loadChapters();
		expect(component.loadError()).toBe('Erro ao carregar conteúdo da lição.');

		chapterService.listChapters.mockReturnValueOnce(of({ status: true, message: 'ok', data: [] }));
		component.loadChapters();
		expect(component.selectedChapterId()).toBeNull();

		chapterService.listChapters.mockReturnValueOnce(throwError(() => ({})));
		component.loadChapters();
		expect(component.loadError()).toBe('Não foi possível carregar os capítulos.');

		// Query param com falha em getSubtopicById cai para loadChapters()
		subtopicService.getSubtopicById.mockReturnValueOnce(throwError(() => ({})));
		(component as any).loadFromRequestedSubtopic(999);
		expect(chapterService.listChapters).toHaveBeenCalled();
	});
});

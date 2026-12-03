const mockPreviewCg = {
	set: jest.fn(),
	move: jest.fn(),
	destroy: jest.fn(),
};
let capturedPreviewConfig: any = null;
const previewCgFactory = jest.fn((_el: HTMLElement, config: any) => {
	capturedPreviewConfig = config;
	return mockPreviewCg;
});

jest.mock('chessground', () => ({
	Chessground: previewCgFactory,
}));

import { TestBed } from '@angular/core/testing';
import { AdminLessonPreviewComponent } from './admin-lesson-preview.component';

describe('AdminLessonPreviewComponent', () => {
	beforeEach(async () => {
		capturedPreviewConfig = null;
		previewCgFactory.mockClear();
		mockPreviewCg.set.mockClear();
		mockPreviewCg.move.mockClear();
		mockPreviewCg.destroy.mockClear();

		await TestBed.configureTestingModule({
			imports: [AdminLessonPreviewComponent],
		}).compileComponents();
	});

	it('initializes board preview, validates moves, plays opponent replies, and resets on error', () => {
		const fixture = TestBed.createComponent(AdminLessonPreviewComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('title', 'Garfo de Cavalo');
		fixture.componentRef.setInput('type', 'BOARD');
		fixture.componentRef.setInput('board', {
			initialFen: '7k/8/8/8/8/8/4P3/K7 w - - 0 1',
			solutionMoves: 'e2e4,d2d4',
			opponentMoves: 'h8g7',
			practiceExplanation: 'Execute os dois lances',
		});
		fixture.detectChanges();

		expect(previewCgFactory).toHaveBeenCalled();

		// Lance incorreto reinicia o exercício
		capturedPreviewConfig.movable.events.after('a1', 'a2');
		expect(component.boardFeedback().kind).toBe('error');
		expect(component.boardMoveIndex()).toBe(0);
		expect(mockPreviewCg.set).toHaveBeenCalledWith({
			fen: '7k/8/8/8/8/8/4P3/K7 w - - 0 1',
		});

		// Primeiro lance correto dispara resposta do oponente
		capturedPreviewConfig.movable.events.after('e2', 'e4');
		expect(component.boardFeedback().kind).toBe('ok');
		expect(component.boardMoveIndex()).toBe(1);
		expect(mockPreviewCg.move).toHaveBeenCalledWith('h8', 'g7');

		// Segundo lance correto conclui o exercício
		capturedPreviewConfig.movable.events.after('d2', 'd4');
		expect(component.boardFeedback().kind).toBe('done');
		expect(component.boardMoveIndex()).toBe(2);

		// Reset manual e retorno ao padrão quando board é null
		component.resetBoardPreview();
		expect(component.boardFeedback().kind).toBe('idle');

		fixture.componentRef.setInput('board', null);
		fixture.detectChanges();
		capturedPreviewConfig.movable.events.after('e2', 'e4');
		expect(component.boardMoveIndex()).toBe(0);

		// opponentMoves null ou curto ignora lance automático sem quebrar
		fixture.componentRef.setInput('board', {
			initialFen: '7k/8/8/8/8/8/4P3/K7 w - - 0 1',
			solutionMoves: 'e2e4,d2d4',
			opponentMoves: null,
			practiceExplanation: null,
		});
		fixture.detectChanges();
		capturedPreviewConfig.movable.events.after('e2', 'e4');
		expect(component.boardMoveIndex()).toBe(1);

		fixture.componentRef.setInput('board', {
			initialFen: '7k/8/8/8/8/8/4P3/K7 w - - 0 1',
			solutionMoves: 'e2e4,d2d4',
			opponentMoves: 'a1',
			practiceExplanation: null,
		});
		fixture.detectChanges();
		capturedPreviewConfig.movable.events.after('e2', 'e4');
		expect(component.boardMoveIndex()).toBe(1);

		fixture.destroy();
		expect(mockPreviewCg.destroy).toHaveBeenCalled();
	});

	it('handles chessground errors gracefully in board preview', () => {
		const fixture = TestBed.createComponent(AdminLessonPreviewComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('title', 'Tabuleiro');
		fixture.componentRef.setInput('type', 'BOARD');
		fixture.componentRef.setInput('board', {
			initialFen: '7k/8/8/8/8/8/4P3/K7 w - - 0 1',
			solutionMoves: 'e2e4,d2d4',
			opponentMoves: 'h8g7',
			practiceExplanation: null,
		});
		fixture.detectChanges();

		mockPreviewCg.set.mockImplementation(() => {
			throw new Error('cg.set fail');
		});
		mockPreviewCg.move.mockImplementation(() => {
			throw new Error('cg.move fail');
		});
		expect(() => component.resetBoardPreview()).not.toThrow();
		expect(() => capturedPreviewConfig.movable.events.after('a1', 'a2')).not.toThrow();
		expect(() => capturedPreviewConfig.movable.events.after('e2', 'e4')).not.toThrow();

		previewCgFactory.mockImplementationOnce(() => {
			throw new Error('init fail');
		});
		(component as any).initChessground();
		expect((component as any).cg).toBeNull();

		(component as any).cg = {
			destroy: jest.fn(() => {
				throw new Error('destroy fail');
			}),
		};
		expect(() => component.ngOnDestroy()).not.toThrow();
		expect((component as any).cg).toBeNull();

		component.previewBoardRef = undefined;
		(component as any).initChessground();
	});

	it('handles quiz selection, confirmation, and reset in MULTIPLE_CHOICE mode', () => {
		const fixture = TestBed.createComponent(AdminLessonPreviewComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('title', 'Quiz');
		fixture.componentRef.setInput('type', 'MULTIPLE_CHOICE');
		fixture.componentRef.setInput('questionText', 'Qual peça pula?');
		fixture.componentRef.setInput('options', [
			{ id: 1, optionText: 'Cavalo', isCorrect: true },
			{ id: 2, optionText: 'Torre', isCorrect: false },
		]);
		fixture.detectChanges();

		// Confirmar sem seleção não muda o estado
		component.confirmQuizAnswer();
		expect(component.quizResult()).toBe('idle');

		// Seleciona errada
		component.selectQuizOption(2);
		component.confirmQuizAnswer();
		expect(component.quizResult()).toBe('wrong');

		// Seleciona correta e trava após acerto
		component.selectQuizOption(1);
		component.confirmQuizAnswer();
		expect(component.quizResult()).toBe('correct');

		component.selectQuizOption(2);
		expect(component.selectedOptionId()).toBe(1);

		component.resetQuizPreview();
		expect(component.selectedOptionId()).toBeNull();
		expect(component.quizResult()).toBe('idle');
	});
});

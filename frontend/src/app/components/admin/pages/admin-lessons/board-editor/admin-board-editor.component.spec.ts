const mockChessgroundInstance = {
	set: jest.fn(),
	getFen: jest.fn().mockReturnValue('rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR'),
	destroy: jest.fn(),
};
let capturedConfig: any = null;
const chessgroundMock = jest.fn((_el: HTMLElement, config: any) => {
	capturedConfig = config;
	return mockChessgroundInstance;
});

jest.mock('chessground', () => ({
	Chessground: chessgroundMock,
}));

import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { of, throwError } from 'rxjs';
import { IAdminBoardContent } from '../../../../../interfaces/admin/IAdminLessonContent';
import { AdminLessonContentService } from '../../../../../services/admin/admin-lesson-content.service';
import { AdminBoardEditorComponent } from './admin-board-editor.component';

describe('AdminBoardEditorComponent', () => {
	let lessonService: Record<string, jest.Mock>;
	let snackBar: { open: jest.Mock };

	const existingBoard: IAdminBoardContent = {
		subtopicId: 10,
		initialFen: '7k/8/8/8/3P4/8/8/K7 b - - 0 1',
		solutionMoves: 'd4d5',
		opponentMoves: 'h8g7',
		practiceExplanation: 'Avance o peão',
	};

	function setup(board: IAdminBoardContent | null = null) {
		lessonService = {
			createBoardContent: jest.fn().mockReturnValue(
				of({ status: true, message: 'Criado!', data: { ...existingBoard, subtopicId: 10 } })
			),
			updateBoardContent: jest.fn().mockReturnValue(
				of({ status: true, message: 'Atualizado!', data: existingBoard })
			),
			deleteBoardContent: jest.fn().mockReturnValue(
				of({ status: true, message: 'Removido!', data: null })
			),
		};
		snackBar = { open: jest.fn() };
		capturedConfig = null;
		chessgroundMock.mockClear();
		mockChessgroundInstance.set.mockClear();
		mockChessgroundInstance.destroy.mockClear();
		mockChessgroundInstance.getFen.mockReturnValue('rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR');

		TestBed.resetTestingModule();
		TestBed.configureTestingModule({
			imports: [AdminBoardEditorComponent],
			providers: [
				{ provide: AdminLessonContentService, useValue: lessonService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		const fixture = TestBed.createComponent(AdminBoardEditorComponent);
		fixture.componentRef.setInput('subtopicId', 10);
		fixture.componentRef.setInput('board', board);
		fixture.detectChanges();
		return fixture;
	}

	it('initializes form from null and existing board and handles chessground lifecycle', () => {
		const fixture = setup(existingBoard);
		const component = fixture.componentInstance;

		expect(component.activeColor()).toBe('b');
		expect(component.form.controls.solutionMoves.value).toBe('d4d5');
		expect(chessgroundMock).toHaveBeenCalled();

		fixture.destroy();
		expect(mockChessgroundInstance.destroy).toHaveBeenCalled();
	});

	it('handles chessground init and destroy errors gracefully', () => {
		const fixture = setup(null);
		const component = fixture.componentInstance;

		chessgroundMock.mockImplementationOnce(() => {
			throw new Error('no canvas');
		});
		component.ngAfterViewInit();
		expect((component as any).cg).toBeNull();

		(component as any).cg = {
			destroy: jest.fn(() => {
				throw new Error('destroy error');
			}),
		};
		expect(() => component.ngOnDestroy()).not.toThrow();
		expect((component as any).cg).toBeNull();

		component.boardRef = undefined;
		component.ngAfterViewInit();
	});

	it('validates FEN formats and handles turn, flip, presets, and applyFenToBoard', () => {
		const fixture = setup(null);
		const component = fixture.componentInstance;
		const fenControl = component.form.controls.initialFen;

		fenControl.setValue('');
		expect(fenControl.hasError('required')).toBe(true);

		fenControl.setValue('8/8/8');
		expect(fenControl.hasError('invalidFen')).toBe(true);

		fenControl.setValue('8/8/8/8 w - -');
		expect(fenControl.hasError('invalidFen')).toBe(true);

		fenControl.setValue('8/8/8/8/8/8/8/8 x - - 0 1');
		expect(fenControl.hasError('invalidFen')).toBe(true);

		component.applyFenToBoard();
		expect(fenControl.touched).toBe(true);

		component.applyPreset('kings');
		expect(component.activeColor()).toBe('w');
		expect(fenControl.value).toContain('4k3/8/8/8/8/8/8/4K3');

		component.applyPreset('start');
		component.setTurn('b');
		expect(component.activeColor()).toBe('b');
		expect(fenControl.value).toContain(' b ');

		fenControl.setValue('4k3/8/8/8/8/8/8/4K3 w - - 0 1');
		component.applyFenToBoard();
		expect(component.activeColor()).toBe('w');

		fenControl.setValue('invalid-single-part');
		component.setTurn('b');

		mockChessgroundInstance.set.mockImplementationOnce(() => {
			throw new Error('render error');
		});
		component.flipBoard();
		expect(component.orientation()).toBe('black');
	});

	it('records board moves in setup, record-solution, and record-opponent modes', () => {
		const fixture = setup(null);
		const component = fixture.componentInstance;

		capturedConfig.movable.events.after('e2', 'e4');
		expect(component.form.controls.initialFen.value).toContain('w KQkq - 0 1');

		component.form.controls.initialFen.setValue('4k3/8/8/8/8/8/8/4K3 w - -');
		component.handleBoardMove('e1', 'd1');
		expect(component.form.controls.initialFen.value).toContain('- - 0 1');

		mockChessgroundInstance.getFen.mockReturnValueOnce('');
		component.handleBoardMove('e1', 'd1');

		component.interactionMode.set('record-solution');
		component.handleBoardMove('e2', 'e4');
		component.handleBoardMove('d2', 'd4');
		expect(component.form.controls.solutionMoves.value).toBe('e2e4,d2d4');

		component.interactionMode.set('record-opponent');
		component.handleBoardMove('e7', 'e5');
		component.handleBoardMove('d7', 'd5');
		expect(component.form.controls.opponentMoves.value).toBe('e7e5,d7d5');
	});

	it('validates, creates, updates, and handles errors on saveBoard', () => {
		const fixture = setup(null);
		const component = fixture.componentInstance;
		const changedSpy = jest.fn();
		component.boardChanged.subscribe(changedSpy);

		component.saveBoard();
		expect(component.form.touched).toBe(true);
		expect(lessonService['createBoardContent']).not.toHaveBeenCalled();

		component.form.controls.solutionMoves.setValue('e2e4');
		component.isSaving.set(true);
		component.saveBoard();
		expect(lessonService['createBoardContent']).not.toHaveBeenCalled();

		component.isSaving.set(false);
		component.saveBoard();
		expect(lessonService['createBoardContent']).toHaveBeenCalledWith(10, {
			initialFen: expect.any(String),
			solutionMoves: 'e2e4',
			opponentMoves: null,
			practiceExplanation: null,
		});
		expect(changedSpy).toHaveBeenCalled();

		lessonService['createBoardContent'].mockReturnValueOnce(of({ status: true, message: '', data: existingBoard }));
		component.form.controls.opponentMoves.setValue('e7e5');
		component.form.controls.practiceExplanation.setValue('Explicação');
		component.saveBoard();
		expect(snackBar.open).toHaveBeenCalledWith('Tabuleiro salvo com sucesso!', 'Fechar', expect.any(Object));

		lessonService['createBoardContent'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'FEN inválido' } }))
		);
		component.saveBoard();
		expect(snackBar.open).toHaveBeenCalledWith('FEN inválido', 'Fechar', { duration: 4500 });

		const editFixture = setup(existingBoard);
		const editComp = editFixture.componentInstance;
		editComp.saveBoard();
		expect(lessonService['updateBoardContent']).toHaveBeenCalledWith(10, expect.any(Object));

		lessonService['updateBoardContent'].mockReturnValueOnce(throwError(() => ({})));
		editComp.saveBoard();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao salvar posição de tabuleiro.', 'Fechar', { duration: 4500 });
	});

	it('confirms, cancels, and deletes board content including error paths', () => {
		const createFixture = setup(null);
		createFixture.componentInstance.confirmDeleteBoard();
		expect(createFixture.componentInstance.showDeleteConfirm()).toBe(false);
		createFixture.componentInstance.executeDeleteBoard();
		expect(lessonService['deleteBoardContent']).not.toHaveBeenCalled();

		const fixture = setup(existingBoard);
		const component = fixture.componentInstance;
		const changedSpy = jest.fn();
		component.boardChanged.subscribe(changedSpy);

		component.confirmDeleteBoard();
		expect(component.showDeleteConfirm()).toBe(true);

		component.isSaving.set(true);
		component.cancelDeleteBoard();
		expect(component.showDeleteConfirm()).toBe(true);

		component.isSaving.set(false);
		component.cancelDeleteBoard();
		expect(component.showDeleteConfirm()).toBe(false);

		component.confirmDeleteBoard();
		component.executeDeleteBoard();
		expect(lessonService['deleteBoardContent']).toHaveBeenCalledWith(10);
		expect(changedSpy).toHaveBeenCalledWith(null);

		lessonService['deleteBoardContent'].mockReturnValueOnce(of({ status: true, message: '', data: null }));
		component.executeDeleteBoard();
		expect(snackBar.open).toHaveBeenCalledWith('Tabuleiro removido com sucesso!', 'Fechar', expect.any(Object));

		lessonService['deleteBoardContent'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Falha ao remover' } }))
		);
		component.executeDeleteBoard();
		expect(snackBar.open).toHaveBeenCalledWith('Falha ao remover', 'Fechar', { duration: 4000 });

		lessonService['deleteBoardContent'].mockReturnValueOnce(throwError(() => ({})));
		component.executeDeleteBoard();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao remover tabuleiro.', 'Fechar', { duration: 4000 });
	});
});

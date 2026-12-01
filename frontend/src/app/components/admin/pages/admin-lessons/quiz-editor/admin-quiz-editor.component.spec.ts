import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { of, throwError } from 'rxjs';
import { IAdminQuizQuestion } from '../../../../../interfaces/admin/IAdminLessonContent';
import { AdminLessonContentService } from '../../../../../services/admin/admin-lesson-content.service';
import { AdminQuizEditorComponent } from './admin-quiz-editor.component';

describe('AdminQuizEditorComponent', () => {
	let lessonService: Record<string, jest.Mock>;
	let snackBar: { open: jest.Mock };

	const existingQuestion: IAdminQuizQuestion = {
		id: 100,
		subtopicId: 20,
		questionText: 'Qual o objetivo?',
		options: [
			{ id: 1, questionId: 100, optionText: 'Xeque-mate', isCorrect: true },
			{ id: 2, questionId: 100, optionText: 'Empate', isCorrect: false },
		],
	};

	beforeEach(() => {
		lessonService = {
			createQuestion: jest.fn().mockReturnValue(
				of({ status: true, message: 'Questão criada', data: existingQuestion })
			),
			updateQuestion: jest.fn().mockReturnValue(
				of({ status: true, message: 'Atualizada', data: existingQuestion })
			),
			deleteQuestion: jest.fn().mockReturnValue(
				of({ status: true, message: 'Excluída', data: null })
			),
			createOption: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Criada',
					data: { id: 3, questionId: 100, optionText: 'Nova', isCorrect: false },
				})
			),
			updateOption: jest.fn().mockImplementation((_s: number, _q: number, optionId: number, payload: any) =>
				of({
					status: true,
					message: 'Atualizada',
					data: { id: optionId, questionId: 100, optionText: 'Op', isCorrect: Boolean(payload.isCorrect) },
				})
			),
			deleteOption: jest.fn().mockReturnValue(
				of({ status: true, message: 'Removida', data: null })
			),
		};

		snackBar = { open: jest.fn() };

		TestBed.configureTestingModule({
			imports: [AdminQuizEditorComponent],
			providers: [
				{ provide: AdminLessonContentService, useValue: lessonService },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});
	});

	it('validates duplicate options and creates question when valid', () => {
		const fixture = TestBed.createComponent(AdminQuizEditorComponent);
		fixture.componentRef.setInput('subtopicId', 20);
		fixture.componentRef.setInput('question', null);
		fixture.detectChanges();

		const component = fixture.componentInstance;
		component.createForm.controls.questionText.setValue('Qual o objetivo?');
		component.optionsArray.at(0).get('optionText')?.setValue('Xeque-mate');
		component.optionsArray.at(1).get('optionText')?.setValue('xeque-mate');

		expect(component.draftValidationError()).toContain('duplicado');
		component.createQuestion();
		expect(lessonService['createQuestion']).not.toHaveBeenCalled();

		component.optionsArray.at(1).get('optionText')?.setValue('Capturar todas as peças');
		expect(component.draftValidationError()).toBeNull();
		component.createQuestion();
		expect(lessonService['createQuestion']).toHaveBeenCalledWith(20, {
			questionText: 'Qual o objetivo?',
			options: [
				{ optionText: 'Xeque-mate', isCorrect: true },
				{ optionText: 'Capturar todas as peças', isCorrect: false },
			],
		});
	});

	it('unmarks previous correct option before marking a new one and blocks deleting last 2 options', () => {
		const fixture = TestBed.createComponent(AdminQuizEditorComponent);
		fixture.componentRef.setInput('subtopicId', 20);
		fixture.componentRef.setInput('question', existingQuestion);
		fixture.detectChanges();

		const component = fixture.componentInstance;
		component.markOptionAsCorrect(existingQuestion.options[1]);

		expect(lessonService['updateOption']).toHaveBeenNthCalledWith(1, 20, 100, 1, { isCorrect: false });
		expect(lessonService['updateOption']).toHaveBeenNthCalledWith(2, 20, 100, 2, { isCorrect: true });

		component.confirmDeleteOption(existingQuestion.options[1]);
		expect(component.confirmDialog()).toBeNull();
		expect(snackBar.open).toHaveBeenCalled();
	});

	it('manages draft options (add, remove, setDraftCorrect) and validates create errors', () => {
		const fixture = TestBed.createComponent(AdminQuizEditorComponent);
		fixture.componentRef.setInput('subtopicId', 20);
		fixture.componentRef.setInput('question', null);
		fixture.detectChanges();
		const component = fixture.componentInstance;

		// Menos que 3 opções não remove
		component.removeDraftOption(0);
		expect(component.optionsArray.length).toBe(2);

		component.addDraftOption();
		expect(component.optionsArray.length).toBe(3);

		// Seleciona índice 2 como correta e testa setDraftCorrect
		component.setDraftCorrect(2);
		expect(component.optionsArray.at(2).get('isCorrect')?.value).toBe(true);
		expect(component.optionsArray.at(0).get('isCorrect')?.value).toBe(false);

		// Remove opção correta e promove índice 0
		component.removeDraftOption(2);
		expect(component.optionsArray.length).toBe(2);
		expect(component.optionsArray.at(0).get('isCorrect')?.value).toBe(true);

		// Remove opção não correta com 3 opções
		component.addDraftOption();
		component.removeDraftOption(2);
		expect(component.optionsArray.length).toBe(2);

		// Erros de validação em createQuestion
		component.createQuestion();
		expect(component.createForm.controls.questionText.touched).toBe(true);

		component.createForm.controls.questionText.setValue('Qual o lance?');
		component.createQuestion();
		expect(snackBar.open).toHaveBeenCalledWith('Preencha o texto de todas as opções.', 'Fechar', {
			duration: 4000,
		});

		// Nenhuma marcada como correta
		component.optionsArray.at(0).get('optionText')?.setValue('A');
		component.optionsArray.at(1).get('optionText')?.setValue('B');
		component.optionsArray.at(0).get('isCorrect')?.setValue(false);
		expect(component.draftValidationError()).toBe('Selecione exatamente uma opção correta.');

		// Menos de 2 opções
		component.optionsArray.removeAt(1);
		expect(component.draftValidationError()).toBe(
			'A questão precisa ter ao menos 2 opções de resposta.'
		);
	});

	it('handles createQuestion busy guard, empty message fallback, and HTTP errors', () => {
		const fixture = TestBed.createComponent(AdminQuizEditorComponent);
		fixture.componentRef.setInput('subtopicId', 20);
		fixture.componentRef.setInput('question', null);
		fixture.detectChanges();
		const component = fixture.componentInstance;

		component.createForm.controls.questionText.setValue('Pergunta');
		component.optionsArray.at(0).get('optionText')?.setValue('Op 1');
		component.optionsArray.at(1).get('optionText')?.setValue('Op 2');

		component.isBusy.set(true);
		component.createQuestion();
		expect(lessonService['createQuestion']).not.toHaveBeenCalled();

		component.isBusy.set(false);
		lessonService['createQuestion'].mockReturnValueOnce(
			of({ status: true, message: '', data: existingQuestion })
		);
		component.createQuestion();
		expect(snackBar.open).toHaveBeenCalledWith(
			'Questão criada com sucesso!',
			'Fechar',
			expect.any(Object)
		);

		lessonService['createQuestion'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Falha ao criar' } }))
		);
		component.createQuestion();
		expect(snackBar.open).toHaveBeenCalledWith('Falha ao criar', 'Fechar', { duration: 4000 });

		lessonService['createQuestion'].mockReturnValueOnce(throwError(() => ({})));
		component.createQuestion();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao criar questão.', 'Fechar', { duration: 4000 });
	});

	it('edits question text and options, handles correct-option errors, adds options, and deletes', () => {
		const threeOptionsQuestion: IAdminQuizQuestion = {
			...existingQuestion,
			options: [
				...existingQuestion.options,
				{ id: 3, questionId: 100, optionText: 'Abandono', isCorrect: false },
			],
		};

		const fixture = TestBed.createComponent(AdminQuizEditorComponent);
		fixture.componentRef.setInput('subtopicId', 20);
		fixture.componentRef.setInput('question', threeOptionsQuestion);
		fixture.detectChanges();
		const component = fixture.componentInstance;
		const draftSpy = jest.fn();
		const changedSpy = jest.fn();
		component.draftChanged.subscribe(draftSpy);
		component.questionChanged.subscribe(changedSpy);

		// onQuestionTextChange e saveQuestionText
		component.setOptionDraftText(1, 'Xeque');
		component.onQuestionTextChange('Novo enunciado');
		expect(draftSpy).toHaveBeenCalledWith(
			expect.objectContaining({
				questionText: 'Novo enunciado',
			})
		);

		component.questionTextEdit.set('   ');
		component.saveQuestionText();
		expect(lessonService['updateQuestion']).not.toHaveBeenCalled();

		component.questionTextEdit.set('Enunciado salvo');
		lessonService['updateQuestion'].mockReturnValueOnce(
			of({ status: true, message: '', data: threeOptionsQuestion })
		);
		component.saveQuestionText();
		expect(snackBar.open).toHaveBeenCalledWith('Enunciado atualizado!', 'Fechar', expect.any(Object));

		lessonService['updateQuestion'].mockReturnValueOnce(throwError(() => ({})));
		component.saveQuestionText();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao atualizar enunciado.', 'Fechar', {
			duration: 4000,
		});

		// saveOptionText (vazio e sucesso/erro)
		expect(component.getOptionDraftText(threeOptionsQuestion.options[1])).toBe('Empate');
		component.setOptionDraftText(2, '   ');
		component.saveOptionText(threeOptionsQuestion.options[1]);
		expect(lessonService['updateOption']).not.toHaveBeenCalled();

		component.setOptionDraftText(2, 'Empate editado');
		lessonService['updateOption'].mockReturnValueOnce(
			of({ status: true, message: '', data: { ...threeOptionsQuestion.options[1], optionText: 'Empate editado' } })
		);
		component.saveOptionText(threeOptionsQuestion.options[1]);
		expect(snackBar.open).toHaveBeenCalledWith('Opção atualizada!', 'Fechar', expect.any(Object));

		lessonService['updateOption'].mockReturnValueOnce(throwError(() => ({})));
		component.saveOptionText(threeOptionsQuestion.options[1]);
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao atualizar opção.', 'Fechar', {
			duration: 4000,
		});

		// markOptionAsCorrect já correta (no-op) e erro
		component.markOptionAsCorrect(threeOptionsQuestion.options[0]);
		lessonService['updateOption'].mockReturnValueOnce(throwError(() => ({})));
		component.markOptionAsCorrect(threeOptionsQuestion.options[1]);
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao alterar opção correta.', 'Fechar', {
			duration: 4000,
		});

		// markOptionAsCorrect sem previousCorrect
		fixture.componentRef.setInput('question', {
			...threeOptionsQuestion,
			options: threeOptionsQuestion.options.map((o) => ({ ...o, isCorrect: false })),
		});
		fixture.detectChanges();
		component.markOptionAsCorrect(threeOptionsQuestion.options[1]);
		expect(changedSpy).toHaveBeenCalled();

		// addNewOption vazio, sucesso e erro
		fixture.componentRef.setInput('question', threeOptionsQuestion);
		fixture.detectChanges();
		component.addNewOption();
		expect(lessonService['createOption']).not.toHaveBeenCalled();

		component.newOptionText.set('Quarta opção');
		lessonService['createOption'].mockReturnValueOnce(
			of({ status: true, message: '', data: { id: 4, questionId: 100, optionText: 'Quarta opção', isCorrect: false } })
		);
		component.addNewOption();
		expect(component.newOptionText()).toBe('');

		component.newOptionText.set('Quinta opção');
		lessonService['createOption'].mockReturnValueOnce(throwError(() => ({})));
		component.addNewOption();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao adicionar opção.', 'Fechar', {
			duration: 4000,
		});

		// confirmDeleteOption bloqueando opção correta e permitindo opção errada
		component.confirmDeleteOption(threeOptionsQuestion.options[0]);
		expect(component.confirmDialog()).toBeNull();

		component.confirmDeleteOption(threeOptionsQuestion.options[2]);
		expect(component.confirmDialog()).not.toBeNull();
		component.cancelConfirmDialog();
		expect(component.confirmDialog()).toBeNull();

		component.confirmDeleteOption(threeOptionsQuestion.options[2]);
		lessonService['deleteOption'].mockReturnValueOnce(of({ status: true, message: '', data: null }));
		component.executeConfirmDialog();
		expect(lessonService['deleteOption']).toHaveBeenCalledWith(20, 100, 3);

		component.confirmDeleteOption(threeOptionsQuestion.options[2]);
		lessonService['deleteOption'].mockReturnValueOnce(throwError(() => ({})));
		component.executeConfirmDialog();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao excluir opção.', 'Fechar', {
			duration: 4000,
		});

		// confirmDeleteQuestion sucesso e erro
		component.confirmDeleteQuestion();
		lessonService['deleteQuestion'].mockReturnValueOnce(of({ status: true, message: '', data: null }));
		component.executeConfirmDialog();
		expect(lessonService['deleteQuestion']).toHaveBeenCalledWith(20, 100);
		expect(changedSpy).toHaveBeenLastCalledWith(null);

		component.confirmDeleteQuestion();
		lessonService['deleteQuestion'].mockReturnValueOnce(throwError(() => ({})));
		component.executeConfirmDialog();
		expect(snackBar.open).toHaveBeenCalledWith('Erro ao excluir questão.', 'Fechar', {
			duration: 4000,
		});
	});
});

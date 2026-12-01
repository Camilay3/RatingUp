import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { of } from 'rxjs';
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
});

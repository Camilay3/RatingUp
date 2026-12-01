import { TestBed } from '@angular/core/testing';
import { IAdminChapter } from '../../../../../interfaces/admin/IAdminChapter';
import { IAdminSubtopic } from '../../../../../interfaces/admin/IAdminSubtopic';
import { AdminSubtopicModalComponent } from './admin-subtopic-modal.component';

describe('AdminSubtopicModalComponent', () => {
	const chapters: IAdminChapter[] = [
		{ id: 1, title: 'Capítulo 1', description: null, displayOrder: 1, subtopicsCount: 1 },
		{ id: 2, title: 'Capítulo 2', description: null, displayOrder: 2, subtopicsCount: 0 },
	];

	const existingSubtopic: IAdminSubtopic = {
		id: 10,
		chapterId: 2,
		chapterTitle: 'Capítulo 2',
		title: 'Garfo de Cavalo',
		type: 'MULTIPLE_CHOICE',
		displayOrder: 3,
		content: null,
		practiceExplanation: null,
	};

	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [AdminSubtopicModalComponent],
		}).compileComponents();
	});

	it('initializes in create and edit modes and switches subtopic type', () => {
		const fixture = TestBed.createComponent(AdminSubtopicModalComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('chapters', chapters);
		fixture.componentRef.setInput('defaultChapterId', 1);
		fixture.componentRef.setInput('subtopic', null);
		fixture.detectChanges();

		expect(component.isEditMode).toBe(false);
		expect(component.form.controls.chapterId.value).toBe(1);
		expect(component.form.controls.type.value).toBe('BOARD');

		component.selectType('MULTIPLE_CHOICE');
		expect(component.form.controls.type.value).toBe('MULTIPLE_CHOICE');
		expect(component.form.controls.type.dirty).toBe(true);

		fixture.componentRef.setInput('subtopic', existingSubtopic);
		fixture.detectChanges();

		expect(component.isEditMode).toBe(true);
		expect(component.form.controls.title.value).toBe('Garfo de Cavalo');
		expect(component.form.controls.displayOrder.value).toBe(3);
	});

	it('respects isSaving on backdrop click and validates/emits payload on submit', () => {
		const fixture = TestBed.createComponent(AdminSubtopicModalComponent);
		const component = fixture.componentInstance;
		const closeSpy = jest.fn();
		const saveSpy = jest.fn();
		component.close.subscribe(closeSpy);
		component.save.subscribe(saveSpy);

		fixture.componentRef.setInput('chapters', chapters);
		fixture.componentRef.setInput('defaultChapterId', 1);
		fixture.detectChanges();

		fixture.componentRef.setInput('isSaving', true);
		fixture.detectChanges();
		component.onBackdropClick();
		expect(closeSpy).not.toHaveBeenCalled();

		fixture.componentRef.setInput('isSaving', false);
		fixture.detectChanges();
		component.onBackdropClick();
		expect(closeSpy).toHaveBeenCalledTimes(1);

		component.onSubmit();
		expect(saveSpy).not.toHaveBeenCalled();
		expect(component.form.touched).toBe(true);

		component.form.setValue({
			title: '  Novo Subtópico  ',
			type: 'BOARD',
			chapterId: 2,
			displayOrder: null,
		});
		component.onSubmit();
		expect(saveSpy).toHaveBeenCalledWith({
			title: 'Novo Subtópico',
			type: 'BOARD',
			chapterId: 2,
			displayOrder: null,
		});

		component.form.controls.displayOrder.setValue('' as any);
		component.onSubmit();
		expect(saveSpy).toHaveBeenLastCalledWith(expect.objectContaining({ displayOrder: null }));

		component.form.controls.displayOrder.setValue(4);
		component.onSubmit();
		expect(saveSpy).toHaveBeenLastCalledWith(expect.objectContaining({ displayOrder: 4 }));
	});
});

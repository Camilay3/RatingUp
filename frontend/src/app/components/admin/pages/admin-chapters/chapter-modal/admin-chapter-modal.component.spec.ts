import { TestBed } from '@angular/core/testing';
import { IAdminChapter } from '../../../../../interfaces/admin/IAdminChapter';
import { AdminChapterModalComponent } from './admin-chapter-modal.component';

describe('AdminChapterModalComponent', () => {
	const existingChapter: IAdminChapter = {
		id: 1,
		title: 'Aberturas Clássicas',
		description: 'Conceitos de desenvolvimento',
		displayOrder: 2,
		subtopicsCount: 3,
	};

	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [AdminChapterModalComponent],
		}).compileComponents();
	});

	it('initializes in create and edit modes', () => {
		const fixture = TestBed.createComponent(AdminChapterModalComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('chapter', null);
		fixture.detectChanges();

		expect(component.isEditMode).toBe(false);
		expect(component.form.controls.title.value).toBe('');
		expect(component.form.controls.description.value).toBe('');
		expect(component.form.controls.displayOrder.value).toBeNull();

		fixture.componentRef.setInput('chapter', existingChapter);
		fixture.detectChanges();

		expect(component.isEditMode).toBe(true);
		expect(component.form.controls.title.value).toBe('Aberturas Clássicas');
		expect(component.form.controls.description.value).toBe('Conceitos de desenvolvimento');
		expect(component.form.controls.displayOrder.value).toBe(2);

		fixture.componentRef.setInput('chapter', { ...existingChapter, description: null });
		fixture.detectChanges();
		expect(component.form.controls.description.value).toBe('');
	});

	it('handles backdrop clicks and form validation/submission', () => {
		const fixture = TestBed.createComponent(AdminChapterModalComponent);
		const component = fixture.componentInstance;
		const closeSpy = jest.fn();
		const saveSpy = jest.fn();
		component.close.subscribe(closeSpy);
		component.save.subscribe(saveSpy);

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
			title: '  Finais de Torres  ',
			description: '  Lucena e Philidor  ',
			displayOrder: null,
		});
		component.onSubmit();
		expect(saveSpy).toHaveBeenCalledWith({
			title: 'Finais de Torres',
			description: 'Lucena e Philidor',
			displayOrder: null,
		});

		component.form.controls.displayOrder.setValue('' as any);
		component.onSubmit();
		expect(saveSpy).toHaveBeenLastCalledWith(expect.objectContaining({ displayOrder: null }));

		component.form.controls.displayOrder.setValue(3);
		component.onSubmit();
		expect(saveSpy).toHaveBeenLastCalledWith(expect.objectContaining({ displayOrder: 3 }));
	});
});

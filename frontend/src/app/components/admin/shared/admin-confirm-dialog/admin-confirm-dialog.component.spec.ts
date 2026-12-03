import { TestBed } from '@angular/core/testing';
import { AdminConfirmDialogComponent } from './admin-confirm-dialog.component';

describe('AdminConfirmDialogComponent', () => {
	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [AdminConfirmDialogComponent],
		}).compileComponents();
	});

	it('renders title, message, variants and emits confirm/cancel events', () => {
		const fixture = TestBed.createComponent(AdminConfirmDialogComponent);
		const component = fixture.componentInstance;
		const confirmSpy = jest.fn();
		const cancelSpy = jest.fn();
		component.confirm.subscribe(confirmSpy);
		component.cancel.subscribe(cancelSpy);

		fixture.componentRef.setInput('title', 'Excluir item');
		fixture.componentRef.setInput('message', 'Deseja confirmar a exclusão?');
		fixture.componentRef.setInput('confirmLabel', 'Excluir');
		fixture.componentRef.setInput('cancelLabel', 'Voltar');
		fixture.componentRef.setInput('variant', 'primary');
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.textContent).toContain('Excluir item');
		expect(el.textContent).toContain('Deseja confirmar a exclusão?');
		expect(el.querySelector('.dialog-icon')?.className).toContain('icon-primary');

		(el.querySelector('.btn-cancel') as HTMLButtonElement).click();
		(el.querySelector('.btn-confirm') as HTMLButtonElement).click();
		expect(cancelSpy).toHaveBeenCalledTimes(1);
		expect(confirmSpy).toHaveBeenCalledTimes(1);
	});

	it('closes on backdrop click only when not busy', () => {
		const fixture = TestBed.createComponent(AdminConfirmDialogComponent);
		const component = fixture.componentInstance;
		const cancelSpy = jest.fn();
		component.cancel.subscribe(cancelSpy);

		fixture.componentRef.setInput('title', 'Aviso');
		fixture.componentRef.setInput('message', 'Mensagem');
		fixture.componentRef.setInput('variant', 'warning');
		fixture.componentRef.setInput('isBusy', true);
		fixture.detectChanges();

		component.onBackdropClick();
		expect(cancelSpy).not.toHaveBeenCalled();

		fixture.componentRef.setInput('isBusy', false);
		fixture.detectChanges();

		component.onBackdropClick();
		expect(cancelSpy).toHaveBeenCalledTimes(1);
	});
});

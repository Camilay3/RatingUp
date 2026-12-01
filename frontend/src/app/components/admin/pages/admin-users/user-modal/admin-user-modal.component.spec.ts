import { TestBed } from '@angular/core/testing';
import { environment } from '../../../../../../environments/environment';
import { IAdminUser } from '../../../../../interfaces/admin/IAdminUser';
import { AdminUserModalComponent } from './admin-user-modal.component';

describe('AdminUserModalComponent', () => {
	const baseUser: IAdminUser = {
		id: 5,
		name: 'Maria Clara Oliveira',
		nickname: 'mariaclara',
		email: 'maria@ratingup.com',
		telefone: '85988887777',
		role: 'USER',
		creationDate: '2026-03-10T12:00:00',
		avatarUrl: '/avatars/maria.png',
		experience: 300,
		active: true,
		blocked: false,
		deletedAt: null,
	};

	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [AdminUserModalComponent],
		}).compileComponents();
	});

	it('computes avatar, status labels/classes, dates, and phone formatting', () => {
		const fixture = TestBed.createComponent(AdminUserModalComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('user', baseUser);
		fixture.componentRef.setInput('mode', 'details');
		fixture.detectChanges();

		expect(component.avatarSrc).toBe(`${environment.apiUrl}/avatars/maria.png`);
		expect(component.statusLabel).toBe('Ativo');
		expect(component.statusClass).toBe('active');
		expect(component.formatDate(null)).toBe('—');
		expect(component.formatDate('data-invalida')).toBe('data-invalida');
		expect(component.formatDate('2026-03-10T12:00:00')).toMatch(/\d{2}\/\d{2}\/2026/);
		expect(component.formatPhone(null)).toBe('—');
		expect(component.formatPhone('85988887777')).toBe('(85) 98888-7777');
		expect(component.formatPhone('8533334444')).toBe('(85) 3333-4444');
		expect(component.formatPhone('12345678')).toBe('12345678');

		fixture.componentRef.setInput('user', { ...baseUser, blocked: true, avatarUrl: null });
		fixture.detectChanges();
		expect(component.avatarSrc).toBe('/userDefault.webp');
		expect(component.statusLabel).toBe('Bloqueado');
		expect(component.statusClass).toBe('blocked');

		fixture.componentRef.setInput('user', { ...baseUser, active: false });
		fixture.detectChanges();
		expect(component.statusLabel).toBe('Desativado');
		expect(component.statusClass).toBe('inactive');
	});

	it('handles backdrop clicks and edit form validation/submission', () => {
		const fixture = TestBed.createComponent(AdminUserModalComponent);
		const component = fixture.componentInstance;
		const closeSpy = jest.fn();
		const saveSpy = jest.fn();
		component.close.subscribe(closeSpy);
		component.save.subscribe(saveSpy);

		fixture.componentRef.setInput('user', baseUser);
		fixture.componentRef.setInput('mode', 'edit');
		fixture.detectChanges();

		fixture.componentRef.setInput('isSaving', true);
		fixture.detectChanges();
		component.onBackdropClick();
		expect(closeSpy).not.toHaveBeenCalled();

		fixture.componentRef.setInput('isSaving', false);
		fixture.detectChanges();
		component.onBackdropClick();
		expect(closeSpy).toHaveBeenCalledTimes(1);

		component.form.controls.email.setValue('invalido');
		component.onSubmit();
		expect(saveSpy).not.toHaveBeenCalled();
		expect(component.form.touched).toBe(true);

		component.form.setValue({
			name: '  Maria Clara Atualizada  ',
			nickname: ' mariaclara ',
			email: ' maria2@ratingup.com ',
			telefone: '85988880000',
		});
		component.onSubmit();
		expect(saveSpy).toHaveBeenCalledWith({
			name: 'Maria Clara Atualizada',
			nickname: 'mariaclara',
			email: 'maria2@ratingup.com',
			telefone: '85988880000',
		});
	});
});

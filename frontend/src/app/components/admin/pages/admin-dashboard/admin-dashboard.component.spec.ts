import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { IMyUser } from '../../../../interfaces/user/IMyUser';
import { AuthService } from '../../../../services/user/auth.service';
import { AdminDashboardComponent } from './admin-dashboard.component';

describe('AdminDashboardComponent', () => {
	beforeEach(async () => {
		const userSignal = signal<IMyUser | null>({
			status: true,
			message: 'ok',
			data: {
				id: 1,
				name: 'Administrador RatingUp',
				nickname: 'MasterAdmin',
				email: 'admin@ratingup.com',
				telefone: '85999998888',
				role: 'ADMIN',
				creationDate: '2026-01-01',
				avatarUrl: null,
			},
		});

		await TestBed.configureTestingModule({
			imports: [AdminDashboardComponent],
			providers: [
				provideRouter([]),
				{
					provide: AuthService,
					useValue: {
						getMyUser: userSignal.asReadonly(),
					},
				},
			],
		}).compileComponents();
	});

	it('greets the admin user and renders quick navigation cards', () => {
		const fixture = TestBed.createComponent(AdminDashboardComponent);
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.querySelector('.welcome-card h2')?.textContent).toContain('MasterAdmin');
		expect(el.querySelector('.welcome-card p')).toBeNull();
		expect(el.querySelectorAll('.section-card')).toHaveLength(4);
	});
});

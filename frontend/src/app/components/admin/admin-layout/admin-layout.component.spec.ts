import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { IMyUser } from '../../../interfaces/user/IMyUser';
import { AuthService } from '../../../services/user/auth.service';
import { AdminLayoutComponent } from './admin-layout.component';

describe('AdminLayoutComponent', () => {
	let userSignal: ReturnType<typeof signal<IMyUser | null>>;
	let logoutMock: jest.Mock;
	let navigateSpy: jest.SpyInstance;

	beforeEach(async () => {
		userSignal = signal<IMyUser | null>({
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

		logoutMock = jest.fn().mockReturnValue(of({ status: true, message: 'ok', data: null }));

		await TestBed.configureTestingModule({
			imports: [AdminLayoutComponent],
			providers: [
				provideRouter([]),
				{
					provide: AuthService,
					useValue: {
						getMyUser: userSignal.asReadonly(),
						logout: logoutMock,
					},
				},
			],
		}).compileComponents();

		navigateSpy = jest.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
	});

	it('renders sidebar links, header profile, role badge, and router outlet', () => {
		const fixture = TestBed.createComponent(AdminLayoutComponent);
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		const navLinks = el.querySelectorAll('.sidebar-nav .nav-item');

		expect(navLinks).toHaveLength(5);
		expect(el.querySelector('a.admin-profile')?.getAttribute('href')).toBe('/perfil');
		expect(el.querySelector('.role-badge')?.textContent?.trim()).toBe('ADMIN');
		expect(el.querySelector('.profile-name')?.textContent?.trim()).toBe('MasterAdmin');
		expect(el.querySelector('router-outlet')).not.toBeNull();

		const logoutBtn = el.querySelector('.logout-btn') as HTMLElement;
		expect(logoutBtn.classList.contains('footer-link')).toBe(true);
		logoutBtn.click();
		expect(logoutMock).toHaveBeenCalledTimes(1);
	});

	it('toggles and closes the mobile sidebar', () => {
		const fixture = TestBed.createComponent(AdminLayoutComponent);
		const component = fixture.componentInstance;

		expect(component.sidebarOpen()).toBe(false);
		component.toggleSidebar();
		expect(component.sidebarOpen()).toBe(true);
		component.closeSidebar();
		expect(component.sidebarOpen()).toBe(false);
	});

	it('returns default avatar when avatarUrl is null and API url when present', () => {
		const fixture = TestBed.createComponent(AdminLayoutComponent);
		const component = fixture.componentInstance;

		expect(component.avatarSrc).toBe('/userDefault.webp');

		userSignal.set({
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
				avatarUrl: '/images/avatars/admin.png',
			},
		});

		expect(component.avatarSrc).toBe(`${environment.apiUrl}/images/avatars/admin.png`);
	});

	it('logs out and redirects to lading page', () => {
		const fixture = TestBed.createComponent(AdminLayoutComponent);
		fixture.componentInstance.logout();

		expect(logoutMock).toHaveBeenCalledTimes(1);
		expect(navigateSpy).toHaveBeenCalledWith(['/lading']);
	});
});

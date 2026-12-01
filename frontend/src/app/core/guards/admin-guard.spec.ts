import { TestBed } from '@angular/core/testing';
import { CanActivateFn, Router } from '@angular/router';
import { firstValueFrom, of, throwError } from 'rxjs';
import { AuthService } from '../../services/user/auth.service';
import { adminGuard } from './admin-guard';

describe('adminGuard', () => {
	const executeGuard: CanActivateFn = (...guardParameters) =>
		TestBed.runInInjectionContext(() => adminGuard(...guardParameters));

	beforeEach(() =>
		TestBed.configureTestingModule({
			providers: [
				{ provide: AuthService, useValue: { me: jest.fn() } },
				{ provide: Router, useValue: { navigate: jest.fn() } },
			],
		})
	);

	it('allows users with ADMIN role', async () => {
		TestBed.inject(AuthService).me = jest
			.fn()
			.mockReturnValue(of({ status: true, message: 'ok', data: { role: 'ADMIN' } }));

		await expect(firstValueFrom(executeGuard({} as any, {} as any) as any)).resolves.toBe(true);
	});

	it('redirects authenticated non-admin users to home', async () => {
		const router = TestBed.inject(Router);
		TestBed.inject(AuthService).me = jest
			.fn()
			.mockReturnValue(of({ status: true, message: 'ok', data: { role: 'USER' } }));

		await expect(firstValueFrom(executeGuard({} as any, {} as any) as any)).resolves.toBe(false);
		expect(router.navigate).toHaveBeenCalledWith(['/']);
	});

	it('redirects unauthenticated users to lading', async () => {
		const router = TestBed.inject(Router);
		TestBed.inject(AuthService).me = jest
			.fn()
			.mockReturnValue(throwError(() => new Error('unauthorized')));

		await expect(firstValueFrom(executeGuard({} as any, {} as any) as any)).resolves.toBe(false);
		expect(router.navigate).toHaveBeenCalledWith(['/lading']);
	});
});

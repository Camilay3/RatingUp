import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AuthService } from '../../services/user/auth.service';

export const adminGuard: CanActivateFn = () => {
	const authService = inject(AuthService);
	const router = inject(Router);

	return authService.me().pipe(
		map((res) => {
			if (res?.data?.role?.toUpperCase() === 'ADMIN') {
				return true;
			}
			router.navigate(['/']);
			return false;
		}),
		catchError(() => {
			router.navigate(['/lading']);
			return of(false);
		})
	);
};

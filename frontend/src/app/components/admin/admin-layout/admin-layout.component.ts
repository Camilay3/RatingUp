import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
	ActivatedRoute,
	NavigationEnd,
	Router,
	RouterLink,
	RouterLinkActive,
	RouterOutlet,
} from '@angular/router';
import { filter } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { AuthService } from '../../../services/user/auth.service';

export interface AdminNavItem {
	label: string;
	route: string;
	icon: string;
}

@Component({
	selector: 'app-admin-layout',
	imports: [RouterOutlet, RouterLink, RouterLinkActive],
	templateUrl: './admin-layout.component.html',
	styleUrls: ['./admin-layout.component.scss'],
})
export class AdminLayoutComponent implements OnInit {
	private readonly authService = inject(AuthService);
	private readonly router = inject(Router);
	private readonly route = inject(ActivatedRoute);
	private readonly destroyRef = inject(DestroyRef);

	readonly navItems: AdminNavItem[] = [
		{ label: 'Visão Geral', route: '/admin/dashboard', icon: 'fa-chart-line' },
		{ label: 'Usuários', route: '/admin/usuarios', icon: 'fa-users' },
		{ label: 'Capítulos', route: '/admin/capitulos', icon: 'fa-book' },
		{ label: 'Subtópicos', route: '/admin/subtopicos', icon: 'fa-layer-group' },
		{ label: 'Conteúdo das Lições', route: '/admin/licoes', icon: 'fa-chess-board' },
	];

	readonly currentUser = this.authService.getMyUser;
	readonly sidebarOpen = signal(false);
	readonly pageTitle = signal('Painel Administrativo');
	readonly pageSubtitle = signal('Gerenciamento da plataforma RatingUp');

	ngOnInit(): void {
		this.updateHeaderFromRoute();

		this.router.events
			.pipe(
				filter((event): event is NavigationEnd => event instanceof NavigationEnd),
				takeUntilDestroyed(this.destroyRef)
			)
			.subscribe(() => this.updateHeaderFromRoute());
	}

	get avatarSrc(): string {
		const avatarUrl = this.currentUser()?.data?.avatarUrl;
		return avatarUrl ? `${environment.apiUrl}${avatarUrl}` : '/userDefault.webp';
	}

	toggleSidebar(): void {
		this.sidebarOpen.update((open) => !open);
	}

	closeSidebar(): void {
		this.sidebarOpen.set(false);
	}

	logout(): void {
		this.authService.logout().subscribe({
			next: () => this.router.navigate(['/lading']),
			error: () => this.router.navigate(['/lading']),
		});
	}

	private updateHeaderFromRoute(): void {
		let active = this.route;
		while (active.firstChild) {
			active = active.firstChild;
		}
		const data = active.snapshot.data;
		this.pageTitle.set(data['title'] ?? 'Painel Administrativo');
		this.pageSubtitle.set(data['subtitle'] ?? 'Gerenciamento da plataforma RatingUp');
	}
}

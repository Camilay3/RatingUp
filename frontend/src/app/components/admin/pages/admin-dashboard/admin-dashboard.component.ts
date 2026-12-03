import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../../services/user/auth.service';

export interface AdminQuickLink {
	title: string;
	description: string;
	route: string;
	icon: string;
}

@Component({
	selector: 'app-admin-dashboard',
	imports: [RouterLink],
	templateUrl: './admin-dashboard.component.html',
	styleUrls: ['./admin-dashboard.component.scss'],
})
export class AdminDashboardComponent {
	private readonly authService = inject(AuthService);
	readonly currentUser = this.authService.getMyUser;

	readonly quickLinks: AdminQuickLink[] = [
		{
			title: 'Usuários',
			description: 'Gerencie contas, edite perfis, altere permissões e controle bloqueios.',
			route: '/admin/usuarios',
			icon: 'fa-users',
		},
		{
			title: 'Capítulos',
			description: 'Crie, edite, exclua e reorganize a ordem dos capítulos do livro.',
			route: '/admin/capitulos',
			icon: 'fa-book',
		},
		{
			title: 'Subtópicos',
			description: 'Configure subtópicos, defina tipos de prática e mova entre capítulos.',
			route: '/admin/subtopicos',
			icon: 'fa-layer-group',
		},
		{
			title: 'Conteúdo das Lições',
			description: 'Edite textos teóricos, posições de tabuleiro e questões de múltipla escolha.',
			route: '/admin/licoes',
			icon: 'fa-chess-board',
		},
	];
}

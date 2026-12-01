import { Routes } from '@angular/router';
import { AdminLayoutComponent } from './admin-layout/admin-layout.component';

export const ADMIN_ROUTES: Routes = [
	{
		path: '',
		component: AdminLayoutComponent,
		children: [
			{ path: '', redirectTo: 'dashboard', pathMatch: 'full' },
			{
				path: 'dashboard',
				loadComponent: () =>
					import('./pages/admin-dashboard/admin-dashboard.component').then(
						(m) => m.AdminDashboardComponent
					),
				data: {
					title: 'Visão Geral',
					subtitle: 'Resumo e atalhos do painel administrativo',
				},
			},
			{
				path: 'usuarios',
				loadComponent: () =>
					import('./pages/admin-section-placeholder/admin-section-placeholder.component').then(
						(m) => m.AdminSectionPlaceholderComponent
					),
				data: {
					title: 'Usuários',
					subtitle: 'Gerenciamento de contas, permissões e bloqueios',
					icon: 'fa-users',
					description: 'Gerencie contas de usuários, altere permissões e controle bloqueios nesta seção.',
				},
			},
			{
				path: 'capitulos',
				loadComponent: () =>
					import('./pages/admin-section-placeholder/admin-section-placeholder.component').then(
						(m) => m.AdminSectionPlaceholderComponent
					),
				data: {
					title: 'Capítulos',
					subtitle: 'Estruturação e ordenação dos capítulos do curso',
					icon: 'fa-book',
					description: 'Crie, edite, exclua e reordene os capítulos do livro nesta seção.',
				},
			},
			{
				path: 'subtopicos',
				loadComponent: () =>
					import('./pages/admin-section-placeholder/admin-section-placeholder.component').then(
						(m) => m.AdminSectionPlaceholderComponent
					),
				data: {
					title: 'Subtópicos',
					subtitle: 'Organização de subtópicos e vínculo com capítulos',
					icon: 'fa-layer-group',
					description: 'Gerencie os subtópicos de cada capítulo e sua ordem de exibição nesta seção.',
				},
			},
			{
				path: 'licoes',
				loadComponent: () =>
					import('./pages/admin-section-placeholder/admin-section-placeholder.component').then(
						(m) => m.AdminSectionPlaceholderComponent
					),
				data: {
					title: 'Conteúdo das Lições',
					subtitle: 'Editor de texto, tabuleiros de xadrez e questões',
					icon: 'fa-chess-board',
					description:
						'Configure o conteúdo teórico, posições de tabuleiro e questões de múltipla escolha nesta seção.',
				},
			},
			{ path: '**', redirectTo: 'dashboard' },
		],
	},
];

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
					import('./pages/admin-users/admin-users.component').then(
						(m) => m.AdminUsersComponent
					),
				data: {
					title: 'Usuários',
					subtitle: 'Gerenciamento de contas, permissões e bloqueios',
				},
			},
			{
				path: 'capitulos',
				loadComponent: () =>
					import('./pages/admin-chapters/admin-chapters.component').then(
						(m) => m.AdminChaptersComponent
					),
				data: {
					title: 'Capítulos',
					subtitle: 'Estruturação e ordenação dos capítulos do curso',
				},
			},
			{
				path: 'capitulos/:chapterId/subtopicos',
				loadComponent: () =>
					import('./pages/admin-subtopics/admin-subtopics.component').then(
						(m) => m.AdminSubtopicsComponent
					),
				data: {
					title: 'Subtópicos do Capítulo',
					subtitle: 'Organização de subtópicos e sequência didática do capítulo',
				},
			},
			{
				path: 'subtopicos',
				loadComponent: () =>
					import('./pages/admin-subtopics/admin-subtopics.component').then(
						(m) => m.AdminSubtopicsComponent
					),
				data: {
					title: 'Subtópicos',
					subtitle: 'Organização de subtópicos e vínculo com capítulos',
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

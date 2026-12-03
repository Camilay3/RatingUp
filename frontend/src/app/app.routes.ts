import { Routes } from '@angular/router';
import { SubtopicoComponent } from './components/subtopico/subtopico.component';
import { BookComponent } from './components/book/book.component';
import { Login } from './components/login/login';
import { authGuard } from './core/guards/auth-guard';
import { adminGuard } from './core/guards/admin-guard';
import { loginGuard } from './core/guards/login-guard';
import { NotFoundComponent } from './components/not-found.component';
import { ProfileComponent } from './components/profile/profile.component';
import { ForgotPassword } from './components/forgot-password/forgot-password';
import { LadingPage } from './components/lading-page/lading-page';
import { Lobby } from './components/lobby/lobby';
import { GameBoard } from './components/game-board/game-board';

export const routes: Routes = [
	
	{path: 'lading', component: LadingPage, canActivate: [loginGuard]},
	{ path: 'acesso', component: Login, canActivate: [loginGuard] },
	{ path: 'esqueci-senha', component: ForgotPassword },

	{ path: '', component: BookComponent, canActivate: [authGuard] },
	{ path: 'subtopico', component: SubtopicoComponent, canActivate: [authGuard] },
	{ path: 'perfil', component: ProfileComponent, canActivate: [authGuard] },
	{ path: 'jogar', component: Lobby, canActivate: [authGuard] },
	{ path: 'partida/:id', component: GameBoard, canActivate: [authGuard] },

	{
		path: 'admin',
		canActivate: [adminGuard],
		canActivateChild: [adminGuard],
		loadChildren: () =>
			import('./components/admin/admin.routes').then((m) => m.ADMIN_ROUTES),
	},

    { path: '**', component: NotFoundComponent },

];

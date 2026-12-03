import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ProfileComponent } from './profile.component';
import { AuthService } from '../../services/user/auth.service';
import { AchievementService } from '../../services/achievements/achievements.service';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatDialog } from '@angular/material/dialog';
import { ActivatedRoute, Router, provideRouter } from '@angular/router';

describe('ProfileComponent', () => {
	let component: ProfileComponent;
	let auth: any;
	let achievementService: any;
	let snack: any;
	let dialog: any;
	let router: any;
	let element: HTMLElement;

	const providers = () => [
		{ provide: AuthService, useValue: auth },
		{ provide: AchievementService, useValue: achievementService },
		{ provide: MatSnackBar, useValue: snack },
		{ provide: MatDialog, useValue: dialog },
		provideRouter([]),
	];

	beforeEach(async () => {
		auth = {
			getMyUser: jest.fn().mockReturnValue({ data: { email: 'user@example.com', avatarUrl: null } }),
			getProgresso: jest.fn().mockReturnValue(of({ data: { chapter: 4 } })),
		};
		achievementService = {
			getAll: jest.fn().mockReturnValue(of([])),
			getMine: jest.fn().mockReturnValue(of([])),
			getByUser: jest.fn().mockReturnValue(of([])),
		};

		snack = { open: jest.fn() };
		dialog = { open: jest.fn() };

		TestBed.overrideComponent(ProfileComponent, {
			set: { providers: [{ provide: MatDialog, useValue: dialog }] },
		});

		await TestBed.configureTestingModule({
			imports: [ProfileComponent],
			providers: providers(),
		}).compileComponents();

		const fixture = TestBed.createComponent(ProfileComponent);
		component = fixture.componentInstance;
		element = fixture.nativeElement;
		router = TestBed.inject(Router);
		jest.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
		fixture.detectChanges();
	});

	it('loads the current chapter, renders achievements showcase, and formats profile values', () => {
		expect(component.capAtual).toBe(4);
		expect(element.querySelector('#conquistas.achievements-wrapper app-achievements')).toBeTruthy();
		expect(component.avatarSrc).toBe('/userDefault.webp');
		expect(component.formatPhone('5511987654321')).toBe('(11) 98765-4321');
		expect(component.formatPhone('12')).toBe('12');
		expect(component.formatDate('2025-04-03')).toBe('03/04/2025');
		expect(component.formatDate(new Date(2025, 0, 2))).toBe('02/01/2025');
		expect(component.formatDate('not-a-date')).toBe('not-a-date');
	});

	it('reports progress loading errors', async () => {
		TestBed.resetTestingModule();

		auth.getProgresso.mockReturnValue(throwError(() => ({ error: { message: 'failed' } })));

		await TestBed.configureTestingModule({
			imports: [ProfileComponent],
			providers: providers(),
		}).compileComponents();

		TestBed.createComponent(ProfileComponent).detectChanges();

		expect(snack.open).toHaveBeenCalledWith('failed', 'Fechar', expect.any(Object));
	});

	it('opens profile dialogs and refreshes the user after edits', () => {
		const afterClosed = jest.fn().mockReturnValue(of(true));
		dialog.open.mockReturnValue({ afterClosed });

		auth.me = jest.fn().mockReturnValue(of({
			data: { email: 'new@example.com', avatarUrl: '/avatar.webp' },
		}));

		component.abrirModal('Nome', 'Ada');

		expect(dialog.open).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({
			data: expect.objectContaining({ fieldKey: 'name', value: 'Ada' }),
		}));

		expect(component.user?.email).toBe('new@example.com');
		expect(component.avatarSrc).toContain('/avatar.webp');

		component.abrirAvatarModal();
		component.abrirModal('Campo desconhecido');
		component.abrirModal('Apelido');
		component.abrirModal('Email');
		component.abrirModal('Telefone');

		expect(dialog.open).toHaveBeenCalledTimes(6);
	});

	it('logs out after changing the password and formats edge cases', () => {
		dialog.open.mockReturnValue({ afterClosed: jest.fn().mockReturnValue(of(true)) });
		auth.logout = jest.fn().mockReturnValueOnce(of(undefined));

		component.solicitarSenha();

		expect(router.navigateByUrl).toHaveBeenCalledWith('/acesso');

		dialog.open.mockReturnValue({ afterClosed: jest.fn().mockReturnValue(of(true)) });
		auth.logout.mockReturnValueOnce(throwError(() => ({ error: { message: 'expired' } })));

		component.solicitarSenha();

		expect(snack.open).toHaveBeenCalledWith('expired', 'Fechar', { duration: 3000 });

		expect(component.formatPhone()).toBe('');
		expect(component.formatPhone('1198765432')).toBe('(11) 9876-5432');
		expect(component.formatPhone('1198')).toBe('(11) 98');
		expect(component.formatPhone('119876')).toBe('(11) 9876');
		expect(component.formatDate()).toBe('');
		expect(component.formatPhone('1234567')).toBe('(12) 3-4567');
		expect(component.formatDate('April 3, 2025')).toBe('03/04/2025');
	});

	it('scrolls to #conquistas when fragment is set', async () => {
		jest.useFakeTimers();
		try {
			TestBed.resetTestingModule();
			await TestBed.configureTestingModule({
				imports: [ProfileComponent],
				providers: [
					...providers(),
					{ provide: ActivatedRoute, useValue: { snapshot: { fragment: 'conquistas' } } },
				],
			}).compileComponents();

			const fixture = TestBed.createComponent(ProfileComponent);
			const scrollSpy = jest.fn();
			fixture.nativeElement.querySelector('#conquistas').scrollIntoView = scrollSpy;
			fixture.detectChanges();
			jest.runAllTimers();

			expect(scrollSpy).toHaveBeenCalled();
		} finally {
			jest.useRealTimers();
		}
	});

	it('renders multiplayer shortcut and handles logout action', () => {
		expect(element.querySelector('.multiplayer-btn')?.getAttribute('routerLink')).toBe('/jogar');
		const logoutBtn = element.querySelector('.logout-btn') as HTMLButtonElement;
		expect(logoutBtn).toBeTruthy();

		auth.logout = jest.fn().mockReturnValueOnce(of(undefined));
		logoutBtn.click();
		expect(router.navigateByUrl).toHaveBeenCalledWith('/acesso');

		auth.logout.mockReturnValueOnce(throwError(() => ({ error: {} })));
		component.sair();
		expect(snack.open).toHaveBeenCalledWith('Erro ao sair da conta', 'Fechar', { duration: 3000 });
	});

	it('renders player title with default fallback and opens TitleSelectorComponent modal', () => {
		expect(element.querySelector('.title-row')?.textContent).toContain('Iniciante');

		const afterClosed = jest.fn().mockReturnValue(of(true));
		dialog.open.mockReturnValue({ afterClosed });
		auth.me = jest.fn().mockReturnValue(of({
			data: { email: 'user@example.com', avatarUrl: null, activeTitle: 'Teórico' },
		}));

		component.abrirTituloModal();

		expect(dialog.open).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({
			data: { currentTitle: 'Iniciante' },
		}));
		expect(component.user?.activeTitle).toBe('Teórico');
	});

});

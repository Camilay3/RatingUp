import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { of, throwError } from 'rxjs';
import { AchievementService } from '../../../services/achievements/achievements.service';
import { AuthService } from '../../../services/user/auth.service';
import { TitleSelectorComponent } from './title-selector.component';

describe('TitleSelectorComponent', () => {
	let fixture: ComponentFixture<TitleSelectorComponent>;
	let component: TitleSelectorComponent;
	let achievementService: { getUnlockedTitles: jest.Mock; updateActiveTitle: jest.Mock };
	let authService: { me: jest.Mock };
	let snackBar: { open: jest.Mock };
	let dialogRef: { close: jest.Mock };

	const createComponent = async (currentTitle: string | null = 'Iniciante') => {
		await TestBed.configureTestingModule({
			imports: [TitleSelectorComponent],
			providers: [
				{ provide: AchievementService, useValue: achievementService },
				{ provide: AuthService, useValue: authService },
				{ provide: MatSnackBar, useValue: snackBar },
				{ provide: MatDialogRef, useValue: dialogRef },
				{ provide: MAT_DIALOG_DATA, useValue: { currentTitle } },
			],
		}).compileComponents();

		fixture = TestBed.createComponent(TitleSelectorComponent);
		component = fixture.componentInstance;
		(component as any).snackBar = snackBar;
		(component as any).dialogRef = dialogRef;
	};

	beforeEach(() => {
		achievementService = {
			getUnlockedTitles: jest.fn(),
			updateActiveTitle: jest.fn(),
		};
		authService = {
			me: jest.fn().mockReturnValue(of({ data: { activeTitle: 'Teórico' } })),
		};
		snackBar = { open: jest.fn() };
		dialogRef = { close: jest.fn() };
	});

	it('loads only unlocked titles and falls back to the first one if currentTitle is absent', async () => {
		await createComponent('Título Antigo');
		achievementService.getUnlockedTitles.mockReturnValueOnce(of(['Iniciante', 'Teórico']));

		fixture.detectChanges();

		expect(component.isLoading).toBe(false);
		expect(component.titles).toEqual(['Iniciante', 'Teórico']);
		expect(component.selectedTitle).toBe('Iniciante');

		const options = Array.from(
			(fixture.nativeElement as HTMLElement).querySelectorAll('.title-option'),
		).map((el) => el.textContent?.trim());
		expect(options).toEqual(['Iniciante', 'Teórico']);
	});

	it('falls back to Iniciante when backend returns empty list', async () => {
		await createComponent(null);
		achievementService.getUnlockedTitles.mockReturnValueOnce(of([]));

		fixture.detectChanges();

		expect(component.titles).toEqual(['Iniciante']);
		expect(component.selectedTitle).toBe('Iniciante');
	});

	it('reports errors when loading unlocked titles fails and supports retry', async () => {
		await createComponent('Iniciante');
		achievementService.getUnlockedTitles.mockReturnValueOnce(
			throwError(() => ({ error: { message: 'falha ao buscar' } })),
		);

		fixture.detectChanges();

		expect(component.loadError).toBe(true);
		expect(snackBar.open).toHaveBeenCalledWith('falha ao buscar', 'Fechar', expect.any(Object));

		achievementService.getUnlockedTitles.mockReturnValueOnce(of(['Iniciante', 'Tático']));
		component.carregarTitulos();

		expect(component.loadError).toBe(false);
		expect(component.titles).toEqual(['Iniciante', 'Tático']);
	});

	it('saves selected title, refreshes user, and closes the dialog', async () => {
		await createComponent('Iniciante');
		achievementService.getUnlockedTitles.mockReturnValueOnce(of(['Iniciante', 'Teórico']));
		achievementService.updateActiveTitle.mockReturnValueOnce(of({ activeTitle: 'Teórico' }));

		fixture.detectChanges();
		component.selecionarTitulo('Teórico');
		component.salvar();

		expect(achievementService.updateActiveTitle).toHaveBeenCalledWith('Teórico');
		expect(authService.me).toHaveBeenCalledWith(true);
		expect(snackBar.open).toHaveBeenCalledWith(
			'Título atualizado',
			'Fechar',
			expect.objectContaining({ duration: 2500 }),
		);
		expect(dialogRef.close).toHaveBeenCalledWith(true);
	});

	it('keeps modal open and shows error message if saving fails', async () => {
		await createComponent('Iniciante');
		achievementService.getUnlockedTitles.mockReturnValueOnce(of(['Iniciante', 'Teórico']));
		achievementService.updateActiveTitle.mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Você ainda não desbloqueou este título.' } })),
		);

		fixture.detectChanges();
		component.selecionarTitulo('Teórico');
		component.salvar();

		expect(component.isSaving).toBe(false);
		expect(dialogRef.close).not.toHaveBeenCalled();
		expect(snackBar.open).toHaveBeenCalledWith(
			'Você ainda não desbloqueou este título.',
			'Fechar',
			expect.any(Object),
		);
	});
});

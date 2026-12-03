import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { AchievementService } from '../../../services/achievements/achievements.service';
import { AuthService } from '../../../services/user/auth.service';

@Component({
	selector: 'app-title-selector',
	imports: [MatDialogModule, MatButtonModule, MatSnackBarModule],
	templateUrl: './title-selector.component.html',
	styleUrls: ['./title-selector.component.scss'],
})
export class TitleSelectorComponent implements OnInit {
	readonly data = inject<{ currentTitle?: string | null }>(MAT_DIALOG_DATA, { optional: true });
	private readonly dialogRef = inject(MatDialogRef<TitleSelectorComponent>);
	private readonly achievementService = inject(AchievementService);
	private readonly authService = inject(AuthService);
	private readonly snackBar = inject(MatSnackBar);
	private readonly cdr = inject(ChangeDetectorRef);

	titles: string[] = [];
	selectedTitle = this.data?.currentTitle?.trim() || 'Iniciante';
	isLoading = true;
	loadError = false;
	isSaving = false;

	ngOnInit() {
		this.carregarTitulos();
	}

	carregarTitulos() {
		this.isLoading = true;
		this.loadError = false;
		this.cdr.detectChanges();

		this.achievementService.getUnlockedTitles().subscribe({
			next: (titles) => {
				this.titles = titles.length ? titles : ['Iniciante'];
				if (!this.titles.includes(this.selectedTitle)) {
					this.selectedTitle = this.titles[0];
				}
				this.isLoading = false;
				this.cdr.detectChanges();
			},
			error: (e) => {
				this.isLoading = false;
				this.loadError = true;
				this.cdr.detectChanges();
				this.snackBar.open(e?.error?.message ?? 'Erro ao carregar títulos', 'Fechar', {
					duration: 3000,
				});
			},
		});
	}

	selecionarTitulo(title: string) {
		if (this.isSaving) return;
		this.selectedTitle = title;
	}

	salvar() {
		if (this.isLoading || this.loadError || this.isSaving || !this.selectedTitle) return;

		this.isSaving = true;
		this.cdr.detectChanges();

		this.achievementService.updateActiveTitle(this.selectedTitle).subscribe({
			next: () => {
				this.snackBar.open('Título atualizado', 'Fechar', {
					duration: 2500,
					panelClass: ['snack-success'],
				});
				this.authService.me(true).subscribe({
					next: () => this.dialogRef.close(true),
					error: () => this.dialogRef.close(true),
				});
			},
			error: (e) => {
				this.isSaving = false;
				this.cdr.detectChanges();
				this.snackBar.open(e?.error?.message || 'Erro ao atualizar título', 'Fechar', {
					duration: 3000,
				});
			},
		});
	}
}

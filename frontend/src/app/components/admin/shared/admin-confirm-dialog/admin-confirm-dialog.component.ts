import { Component, input, output } from '@angular/core';

@Component({
	selector: 'app-admin-confirm-dialog',
	templateUrl: './admin-confirm-dialog.component.html',
	styleUrls: ['./admin-confirm-dialog.component.scss'],
})
export class AdminConfirmDialogComponent {
	readonly title = input.required<string>();
	readonly message = input.required<string>();
	readonly confirmLabel = input('Confirmar');
	readonly cancelLabel = input('Cancelar');
	readonly variant = input<'danger' | 'warning' | 'primary'>('danger');
	readonly isBusy = input(false);

	readonly confirm = output<void>();
	readonly cancel = output<void>();

	onBackdropClick(): void {
		if (!this.isBusy()) {
			this.cancel.emit();
		}
	}
}

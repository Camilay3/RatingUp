import { Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { environment } from '../../../../../../environments/environment';
import { IAdminUser, IAdminUserUpdatePayload } from '../../../../../interfaces/admin/IAdminUser';

@Component({
	selector: 'app-admin-user-modal',
	imports: [ReactiveFormsModule],
	templateUrl: './admin-user-modal.component.html',
	styleUrls: ['./admin-user-modal.component.scss'],
})
export class AdminUserModalComponent {
	private readonly fb = inject(FormBuilder);

	readonly user = input.required<IAdminUser>();
	readonly mode = input.required<'details' | 'edit'>();
	readonly isSaving = input(false);

	readonly close = output<void>();
	readonly switchToEdit = output<void>();
	readonly save = output<IAdminUserUpdatePayload>();

	readonly form = this.fb.nonNullable.group({
		name: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(100)]],
		nickname: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(16)]],
		email: ['', [Validators.required, Validators.email]],
		telefone: ['', [Validators.required, Validators.pattern(/^\d{8,11}$/)]],
	});

	constructor() {
		effect(() => {
			const current = this.user();
			this.form.reset({
				name: current.name ?? '',
				nickname: current.nickname ?? '',
				email: current.email ?? '',
				telefone: current.telefone ?? '',
			});
		});
	}

	get avatarSrc(): string {
		const url = this.user().avatarUrl;
		return url ? `${environment.apiUrl}${url}` : '/userDefault.webp';
	}

	get statusLabel(): string {
		const current = this.user();
		if (!current.active) return 'Desativado';
		if (current.blocked) return 'Bloqueado';
		return 'Ativo';
	}

	get statusClass(): string {
		const current = this.user();
		if (!current.active) return 'inactive';
		if (current.blocked) return 'blocked';
		return 'active';
	}

	formatDate(value: string | null): string {
		if (!value) return '—';
		const parsed = new Date(value);
		return Number.isNaN(parsed.getTime())
			? value
			: parsed.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric' });
	}

	formatPhone(value: string | null): string {
		if (!value) return '—';
		const digits = value.replace(/\D/g, '');
		if (digits.length === 11) {
			return digits.replace(/(\d{2})(\d{5})(\d{4})/, '($1) $2-$3');
		}
		if (digits.length === 10) {
			return digits.replace(/(\d{2})(\d{4})(\d{4})/, '($1) $2-$3');
		}
		return value;
	}

	onBackdropClick(): void {
		if (!this.isSaving()) {
			this.close.emit();
		}
	}

	onSubmit(): void {
		if (this.form.invalid) {
			this.form.markAllAsTouched();
			return;
		}
		const raw = this.form.getRawValue();
		this.save.emit({
			name: raw.name.trim(),
			nickname: raw.nickname.trim(),
			email: raw.email.trim(),
			telefone: raw.telefone.replace(/\D/g, ''),
		});
	}
}

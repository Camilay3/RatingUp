import { Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import {
	IAdminChapter,
	IAdminChapterCreatePayload,
} from '../../../../../interfaces/admin/IAdminChapter';

@Component({
	selector: 'app-admin-chapter-modal',
	imports: [ReactiveFormsModule],
	templateUrl: './admin-chapter-modal.component.html',
	styleUrls: ['./admin-chapter-modal.component.scss'],
})
export class AdminChapterModalComponent {
	private readonly fb = inject(FormBuilder);

	readonly chapter = input<IAdminChapter | null>(null);
	readonly nextOrder = input(1);
	readonly isSaving = input(false);

	readonly close = output<void>();
	readonly save = output<IAdminChapterCreatePayload>();

	readonly form = this.fb.group({
		title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(255)]],
		description: ['', [Validators.maxLength(2000)]],
		displayOrder: [null as number | null, [Validators.min(1)]],
	});

	constructor() {
		effect(() => {
			const current = this.chapter();
			this.form.reset({
				title: current?.title ?? '',
				description: current?.description ?? '',
				displayOrder: current?.displayOrder ?? null,
			});
		});
	}

	get isEditMode(): boolean {
		return this.chapter() !== null;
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
		const orderValue =
			raw.displayOrder === null || raw.displayOrder === undefined || String(raw.displayOrder) === ''
				? null
				: Number(raw.displayOrder);

		this.save.emit({
			title: (raw.title ?? '').trim(),
			description: (raw.description ?? '').trim(),
			displayOrder: orderValue,
		});
	}
}

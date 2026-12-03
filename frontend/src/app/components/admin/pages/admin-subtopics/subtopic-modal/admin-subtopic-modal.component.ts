import { Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { IAdminChapter } from '../../../../../interfaces/admin/IAdminChapter';
import {
	IAdminSubtopic,
	IAdminSubtopicCreatePayload,
	SubtopicType,
} from '../../../../../interfaces/admin/IAdminSubtopic';

@Component({
	selector: 'app-admin-subtopic-modal',
	imports: [ReactiveFormsModule],
	templateUrl: './admin-subtopic-modal.component.html',
	styleUrls: ['./admin-subtopic-modal.component.scss'],
})
export class AdminSubtopicModalComponent {
	private readonly fb = inject(FormBuilder);

	readonly subtopic = input<IAdminSubtopic | null>(null);
	readonly chapters = input<IAdminChapter[]>([]);
	readonly defaultChapterId = input.required<number>();
	readonly nextOrder = input(1);
	readonly isSaving = input(false);

	readonly close = output<void>();
	readonly save = output<IAdminSubtopicCreatePayload>();

	readonly form = this.fb.group({
		title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(255)]],
		type: ['BOARD' as SubtopicType, [Validators.required]],
		chapterId: [0, [Validators.required, Validators.min(1)]],
		displayOrder: [null as number | null, [Validators.min(1)]],
	});

	constructor() {
		effect(() => {
			const current = this.subtopic();
			const fallbackChapterId = this.defaultChapterId();
			this.form.reset({
				title: current?.title ?? '',
				type: current?.type ?? 'BOARD',
				chapterId: current?.chapterId ?? fallbackChapterId,
				displayOrder: current?.displayOrder ?? null,
			});
		});
	}

	get isEditMode(): boolean {
		return this.subtopic() !== null;
	}

	selectType(type: SubtopicType): void {
		this.form.controls.type.setValue(type);
		this.form.controls.type.markAsDirty();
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
			type: (raw.type ?? 'BOARD') as SubtopicType,
			chapterId: Number(raw.chapterId),
			displayOrder: orderValue,
		});
	}
}

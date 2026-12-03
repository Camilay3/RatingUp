import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
	selector: 'app-admin-section-placeholder',
	imports: [RouterLink],
	templateUrl: './admin-section-placeholder.component.html',
	styleUrls: ['./admin-section-placeholder.component.scss'],
})
export class AdminSectionPlaceholderComponent {
	private readonly data = inject(ActivatedRoute).snapshot.data;

	readonly title: string = this.data['title'] ?? 'Seção Administrativa';
	readonly icon: string = this.data['icon'] ?? 'fa-screwdriver-wrench';
	readonly description: string =
		this.data['description'] ?? 'Esta seção faz parte da estrutura do painel administrativo.';
}

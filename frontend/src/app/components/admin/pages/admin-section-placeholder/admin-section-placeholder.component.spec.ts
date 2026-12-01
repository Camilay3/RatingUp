import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { AdminSectionPlaceholderComponent } from './admin-section-placeholder.component';

describe('AdminSectionPlaceholderComponent', () => {
	function createWithData(data: Record<string, string>) {
		TestBed.resetTestingModule();
		TestBed.configureTestingModule({
			imports: [AdminSectionPlaceholderComponent],
			providers: [
				provideRouter([]),
				{ provide: ActivatedRoute, useValue: { snapshot: { data } } },
			],
		});
		const fixture = TestBed.createComponent(AdminSectionPlaceholderComponent);
		fixture.detectChanges();
		return fixture;
	}

	it('uses route data when provided', () => {
		const fixture = createWithData({
			title: 'Auditoria',
			icon: 'fa-shield-halved',
			description: 'Logs administrativos.',
		});
		const component = fixture.componentInstance;

		expect(component.title).toBe('Auditoria');
		expect(component.icon).toBe('fa-shield-halved');
		expect(component.description).toBe('Logs administrativos.');
	});

	it('falls back to default metadata when route data is empty', () => {
		const fixture = createWithData({});
		const component = fixture.componentInstance;

		expect(component.title).toBe('Seção Administrativa');
		expect(component.icon).toBe('fa-screwdriver-wrench');
		expect(component.description).toContain('painel administrativo');
	});
});

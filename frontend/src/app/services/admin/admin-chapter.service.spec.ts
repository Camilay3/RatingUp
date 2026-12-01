import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AdminChapterService } from './admin-chapter.service';

describe('AdminChapterService', () => {
	let service: AdminChapterService;
	let httpMock: HttpTestingController;
	const baseUrl = environment.apiUrl;

	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [provideHttpClient(), provideHttpClientTesting()],
		});
		service = TestBed.inject(AdminChapterService);
		httpMock = TestBed.inject(HttpTestingController);
	});

	afterEach(() => httpMock.verify());

	it('lists all chapters', () => {
		service.listChapters().subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: [] });
	});

	it('gets a chapter by id', () => {
		service.getChapterById(3).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos/3`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('creates a chapter with POST', () => {
		const payload = { title: 'Finais Básicos', description: 'Estudo de finais', displayOrder: 10 };
		service.createChapter(payload).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos`);
		expect(req.request.method).toBe('POST');
		expect(req.request.body).toEqual(payload);
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('updates a chapter with PUT', () => {
		const payload = { title: 'Finais de Torre', description: 'Atualizado', displayOrder: 2 };
		service.updateChapter(3, payload).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos/3`);
		expect(req.request.method).toBe('PUT');
		expect(req.request.body).toEqual(payload);
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('deletes a chapter with DELETE', () => {
		service.deleteChapter(3).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos/3`);
		expect(req.request.method).toBe('DELETE');
		req.flush({ status: true, message: 'ok', data: null });
	});

	it('reorders chapters with PATCH', () => {
		service.reorderChapters([2, 1]).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/capitulos/reordenar`);
		expect(req.request.method).toBe('PATCH');
		expect(req.request.body).toEqual({ chapterIds: [2, 1] });
		req.flush({ status: true, message: 'ok', data: [] });
	});
});

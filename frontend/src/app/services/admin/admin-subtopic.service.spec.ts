import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AdminSubtopicService } from './admin-subtopic.service';

describe('AdminSubtopicService', () => {
	let service: AdminSubtopicService;
	let httpMock: HttpTestingController;
	const baseUrl = environment.apiUrl;

	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [provideHttpClient(), provideHttpClientTesting()],
		});
		service = TestBed.inject(AdminSubtopicService);
		httpMock = TestBed.inject(HttpTestingController);
	});

	afterEach(() => httpMock.verify());

	it('lists all subtopics when chapterId is omitted', () => {
		service.listSubtopics().subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: [] });
	});

	it('lists subtopics filtered by chapterId', () => {
		service.listSubtopics(2).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos?chapterId=2`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: [] });
	});

	it('gets a subtopic by id', () => {
		service.getSubtopicById(10).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos/10`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('creates a subtopic with POST', () => {
		const payload = {
			chapterId: 1,
			title: 'Movimento do Cavalo',
			type: 'BOARD' as const,
			displayOrder: 2,
		};
		service.createSubtopic(payload).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos`);
		expect(req.request.method).toBe('POST');
		expect(req.request.body).toEqual(payload);
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('updates a subtopic with PUT', () => {
		const payload = { title: 'Quiz Inicial', type: 'MULTIPLE_CHOICE' as const, chapterId: 2 };
		service.updateSubtopic(10, payload).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos/10`);
		expect(req.request.method).toBe('PUT');
		expect(req.request.body).toEqual(payload);
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('deletes a subtopic with DELETE', () => {
		service.deleteSubtopic(10).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos/10`);
		expect(req.request.method).toBe('DELETE');
		req.flush({ status: true, message: 'ok', data: null });
	});

	it('reorders subtopics with PATCH', () => {
		service.reorderSubtopics(1, [20, 10]).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/subtopicos/reordenar`);
		expect(req.request.method).toBe('PATCH');
		expect(req.request.body).toEqual({ chapterId: 1, subtopicIds: [20, 10] });
		req.flush({ status: true, message: 'ok', data: [] });
	});
});

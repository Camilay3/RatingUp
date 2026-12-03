import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AdminLessonContentService } from './admin-lesson-content.service';

describe('AdminLessonContentService', () => {
	let service: AdminLessonContentService;
	let httpMock: HttpTestingController;
	const baseUrl = environment.apiUrl;

	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [provideHttpClient(), provideHttpClientTesting()],
		});
		service = TestBed.inject(AdminLessonContentService);
		httpMock = TestBed.inject(HttpTestingController);
	});

	afterEach(() => httpMock.verify());

	it('gets lesson overview and updates text content', () => {
		service.getLessonContent(10).subscribe();
		const getReq = httpMock.expectOne(`${baseUrl}/admin/licoes/10`);
		expect(getReq.request.method).toBe('GET');
		getReq.flush({ status: true, message: 'ok', data: {} });

		service.updateLessonTextContent(10, '<p>Teoria</p>').subscribe();
		const putReq = httpMock.expectOne(`${baseUrl}/admin/licoes/10/conteudo`);
		expect(putReq.request.method).toBe('PUT');
		expect(putReq.request.body).toEqual({ content: '<p>Teoria</p>' });
		putReq.flush({ status: true, message: 'ok', data: {} });
	});

	it('manages board content CRUD', () => {
		const payload = {
			initialFen: '7k/8/8/8/3P4/8/8/K7 w - - 0 1',
			solutionMoves: 'd4d5',
			opponentMoves: null,
			practiceExplanation: 'Avance o peão',
		};

		service.createBoardContent(10, payload).subscribe();
		const postReq = httpMock.expectOne(`${baseUrl}/admin/licoes/10/tabuleiros`);
		expect(postReq.request.method).toBe('POST');
		expect(postReq.request.body).toEqual(payload);
		postReq.flush({ status: true, message: 'ok', data: {} });

		service.updateBoardContent(10, payload).subscribe();
		const putReq = httpMock.expectOne(`${baseUrl}/admin/licoes/10/tabuleiros`);
		expect(putReq.request.method).toBe('PUT');
		putReq.flush({ status: true, message: 'ok', data: {} });

		service.deleteBoardContent(10).subscribe();
		const delReq = httpMock.expectOne(`${baseUrl}/admin/licoes/10/tabuleiros`);
		expect(delReq.request.method).toBe('DELETE');
		delReq.flush({ status: true, message: 'ok', data: null });
	});

	it('manages multiple choice questions and options CRUD', () => {
		service
			.createQuestion(20, {
				questionText: 'Pergunta?',
				options: [
					{ optionText: 'A', isCorrect: true },
					{ optionText: 'B', isCorrect: false },
				],
			})
			.subscribe();
		const createQ = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes`);
		expect(createQ.request.method).toBe('POST');
		createQ.flush({ status: true, message: 'ok', data: {} });

		service.updateQuestion(20, 100, 'Atualizada').subscribe();
		const updateQ = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes/100`);
		expect(updateQ.request.method).toBe('PUT');
		expect(updateQ.request.body).toEqual({ questionText: 'Atualizada' });
		updateQ.flush({ status: true, message: 'ok', data: {} });

		service.createOption(20, 100, { optionText: 'C', isCorrect: false }).subscribe();
		const createO = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes/100/opcoes`);
		expect(createO.request.method).toBe('POST');
		createO.flush({ status: true, message: 'ok', data: {} });

		service.updateOption(20, 100, 1001, { isCorrect: true }).subscribe();
		const updateO = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes/100/opcoes/1001`);
		expect(updateO.request.method).toBe('PUT');
		updateO.flush({ status: true, message: 'ok', data: {} });

		service.deleteOption(20, 100, 1002).subscribe();
		const delO = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes/100/opcoes/1002`);
		expect(delO.request.method).toBe('DELETE');
		delO.flush({ status: true, message: 'ok', data: null });

		service.deleteQuestion(20, 100).subscribe();
		const delQ = httpMock.expectOne(`${baseUrl}/admin/licoes/20/questoes/100`);
		expect(delQ.request.method).toBe('DELETE');
		delQ.flush({ status: true, message: 'ok', data: null });
	});
});

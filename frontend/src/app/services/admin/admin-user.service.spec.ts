import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AdminUserService } from './admin-user.service';

describe('AdminUserService', () => {
	let service: AdminUserService;
	let httpMock: HttpTestingController;
	const baseUrl = environment.apiUrl;

	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [provideHttpClient(), provideHttpClientTesting()],
		});
		service = TestBed.inject(AdminUserService);
		httpMock = TestBed.inject(HttpTestingController);
	});

	afterEach(() => httpMock.verify());

	it('lists all users', () => {
		service.listUsers().subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/listar`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: [] });
	});

	it('gets a user by id', () => {
		service.getUserById(7).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/buscar/7`);
		expect(req.request.method).toBe('GET');
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('updates user data with PUT', () => {
		const payload = {
			name: 'Maria da Silva',
			nickname: 'mariachess',
			email: 'maria@ratingup.com',
			telefone: '85999998888',
		};
		service.updateUser(2, payload).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/2`);
		expect(req.request.method).toBe('PUT');
		expect(req.request.body).toEqual(payload);
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('deactivates a user with DELETE', () => {
		service.deactivateUser(2).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/2`);
		expect(req.request.method).toBe('DELETE');
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('reactivates a user with PATCH', () => {
		service.reactivateUser(2).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/2/reativar`);
		expect(req.request.method).toBe('PATCH');
		expect(req.request.body).toEqual({});
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('updates user role with PATCH', () => {
		service.updateUserRole(2, 'ADMIN').subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/2/role`);
		expect(req.request.method).toBe('PATCH');
		expect(req.request.body).toEqual({ role: 'ADMIN' });
		req.flush({ status: true, message: 'ok', data: {} });
	});

	it('updates block status with PATCH', () => {
		service.updateUserBlockStatus(2, true).subscribe();
		const req = httpMock.expectOne(`${baseUrl}/admin/contas/2/bloqueio`);
		expect(req.request.method).toBe('PATCH');
		expect(req.request.body).toEqual({ blocked: true });
		req.flush({ status: true, message: 'ok', data: {} });
	});
});

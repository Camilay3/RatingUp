import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
	IAdminApiResponse,
	IAdminUser,
	IAdminUserUpdatePayload,
	UserRole,
} from '../../interfaces/admin/IAdminUser';

@Injectable({
	providedIn: 'root',
})
export class AdminUserService {
	private readonly http = inject(HttpClient);
	private readonly apiUrl = environment.apiUrl;

	listUsers(): Observable<IAdminApiResponse<IAdminUser[]>> {
		return this.http.get<IAdminApiResponse<IAdminUser[]>>(`${this.apiUrl}/admin/contas/listar`);
	}

	getUserById(id: number): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.get<IAdminApiResponse<IAdminUser>>(
			`${this.apiUrl}/admin/contas/buscar/${id}`
		);
	}

	updateUser(id: number, payload: IAdminUserUpdatePayload): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.put<IAdminApiResponse<IAdminUser>>(
			`${this.apiUrl}/admin/contas/${id}`,
			payload
		);
	}

	deactivateUser(id: number): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.delete<IAdminApiResponse<IAdminUser>>(`${this.apiUrl}/admin/contas/${id}`);
	}

	reactivateUser(id: number): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.patch<IAdminApiResponse<IAdminUser>>(
			`${this.apiUrl}/admin/contas/${id}/reativar`,
			{}
		);
	}

	updateUserRole(id: number, role: UserRole): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.patch<IAdminApiResponse<IAdminUser>>(
			`${this.apiUrl}/admin/contas/${id}/role`,
			{ role }
		);
	}

	updateUserBlockStatus(id: number, blocked: boolean): Observable<IAdminApiResponse<IAdminUser>> {
		return this.http.patch<IAdminApiResponse<IAdminUser>>(
			`${this.apiUrl}/admin/contas/${id}/bloqueio`,
			{ blocked }
		);
	}
}

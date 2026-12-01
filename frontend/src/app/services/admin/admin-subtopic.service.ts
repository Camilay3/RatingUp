import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
	IAdminSubtopic,
	IAdminSubtopicCreatePayload,
	IAdminSubtopicUpdatePayload,
} from '../../interfaces/admin/IAdminSubtopic';
import { IAdminApiResponse } from '../../interfaces/admin/IAdminUser';

@Injectable({
	providedIn: 'root',
})
export class AdminSubtopicService {
	private readonly http = inject(HttpClient);
	private readonly apiUrl = environment.apiUrl;

	listSubtopics(chapterId?: number): Observable<IAdminApiResponse<IAdminSubtopic[]>> {
		let params = new HttpParams();
		if (chapterId !== undefined && chapterId !== null) {
			params = params.set('chapterId', String(chapterId));
		}
		return this.http.get<IAdminApiResponse<IAdminSubtopic[]>>(`${this.apiUrl}/admin/subtopicos`, {
			params,
		});
	}

	getSubtopicById(id: number): Observable<IAdminApiResponse<IAdminSubtopic>> {
		return this.http.get<IAdminApiResponse<IAdminSubtopic>>(`${this.apiUrl}/admin/subtopicos/${id}`);
	}

	createSubtopic(
		payload: IAdminSubtopicCreatePayload
	): Observable<IAdminApiResponse<IAdminSubtopic>> {
		return this.http.post<IAdminApiResponse<IAdminSubtopic>>(
			`${this.apiUrl}/admin/subtopicos`,
			payload
		);
	}

	updateSubtopic(
		id: number,
		payload: IAdminSubtopicUpdatePayload
	): Observable<IAdminApiResponse<IAdminSubtopic>> {
		return this.http.put<IAdminApiResponse<IAdminSubtopic>>(
			`${this.apiUrl}/admin/subtopicos/${id}`,
			payload
		);
	}

	deleteSubtopic(id: number): Observable<IAdminApiResponse<void>> {
		return this.http.delete<IAdminApiResponse<void>>(`${this.apiUrl}/admin/subtopicos/${id}`);
	}

	reorderSubtopics(
		chapterId: number,
		subtopicIds: number[]
	): Observable<IAdminApiResponse<IAdminSubtopic[]>> {
		return this.http.patch<IAdminApiResponse<IAdminSubtopic[]>>(
			`${this.apiUrl}/admin/subtopicos/reordenar`,
			{ chapterId, subtopicIds }
		);
	}
}

import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
	IAdminChapter,
	IAdminChapterCreatePayload,
	IAdminChapterUpdatePayload,
} from '../../interfaces/admin/IAdminChapter';
import { IAdminApiResponse } from '../../interfaces/admin/IAdminUser';

@Injectable({
	providedIn: 'root',
})
export class AdminChapterService {
	private readonly http = inject(HttpClient);
	private readonly apiUrl = environment.apiUrl;

	listChapters(): Observable<IAdminApiResponse<IAdminChapter[]>> {
		return this.http.get<IAdminApiResponse<IAdminChapter[]>>(`${this.apiUrl}/admin/capitulos`);
	}

	getChapterById(id: number): Observable<IAdminApiResponse<IAdminChapter>> {
		return this.http.get<IAdminApiResponse<IAdminChapter>>(`${this.apiUrl}/admin/capitulos/${id}`);
	}

	createChapter(payload: IAdminChapterCreatePayload): Observable<IAdminApiResponse<IAdminChapter>> {
		return this.http.post<IAdminApiResponse<IAdminChapter>>(
			`${this.apiUrl}/admin/capitulos`,
			payload
		);
	}

	updateChapter(
		id: number,
		payload: IAdminChapterUpdatePayload
	): Observable<IAdminApiResponse<IAdminChapter>> {
		return this.http.put<IAdminApiResponse<IAdminChapter>>(
			`${this.apiUrl}/admin/capitulos/${id}`,
			payload
		);
	}

	deleteChapter(id: number): Observable<IAdminApiResponse<void>> {
		return this.http.delete<IAdminApiResponse<void>>(`${this.apiUrl}/admin/capitulos/${id}`);
	}

	reorderChapters(chapterIds: number[]): Observable<IAdminApiResponse<IAdminChapter[]>> {
		return this.http.patch<IAdminApiResponse<IAdminChapter[]>>(
			`${this.apiUrl}/admin/capitulos/reordenar`,
			{ chapterIds }
		);
	}
}

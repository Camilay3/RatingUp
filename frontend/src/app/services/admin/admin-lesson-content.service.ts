import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
	IAdminBoardContent,
	IAdminBoardContentPayload,
	IAdminLessonOverview,
	IAdminOptionCreatePayload,
	IAdminOptionUpdatePayload,
	IAdminQuestionCreatePayload,
	IAdminQuizOption,
	IAdminQuizQuestion,
} from '../../interfaces/admin/IAdminLessonContent';
import { IAdminApiResponse } from '../../interfaces/admin/IAdminUser';

@Injectable({
	providedIn: 'root',
})
export class AdminLessonContentService {
	private readonly http = inject(HttpClient);
	private readonly apiUrl = environment.apiUrl;

	getLessonContent(subtopicId: number): Observable<IAdminApiResponse<IAdminLessonOverview>> {
		return this.http.get<IAdminApiResponse<IAdminLessonOverview>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}`
		);
	}

	updateLessonTextContent(
		subtopicId: number,
		content: string
	): Observable<IAdminApiResponse<IAdminLessonOverview>> {
		return this.http.put<IAdminApiResponse<IAdminLessonOverview>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/conteudo`,
			{ content }
		);
	}

	getBoardContent(subtopicId: number): Observable<IAdminApiResponse<IAdminBoardContent>> {
		return this.http.get<IAdminApiResponse<IAdminBoardContent>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/tabuleiros`
		);
	}

	createBoardContent(
		subtopicId: number,
		payload: IAdminBoardContentPayload
	): Observable<IAdminApiResponse<IAdminBoardContent>> {
		return this.http.post<IAdminApiResponse<IAdminBoardContent>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/tabuleiros`,
			payload
		);
	}

	updateBoardContent(
		subtopicId: number,
		payload: IAdminBoardContentPayload
	): Observable<IAdminApiResponse<IAdminBoardContent>> {
		return this.http.put<IAdminApiResponse<IAdminBoardContent>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/tabuleiros`,
			payload
		);
	}

	deleteBoardContent(subtopicId: number): Observable<IAdminApiResponse<void>> {
		return this.http.delete<IAdminApiResponse<void>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/tabuleiros`
		);
	}

	getQuestion(subtopicId: number): Observable<IAdminApiResponse<IAdminQuizQuestion>> {
		return this.http.get<IAdminApiResponse<IAdminQuizQuestion>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes`
		);
	}

	createQuestion(
		subtopicId: number,
		payload: IAdminQuestionCreatePayload
	): Observable<IAdminApiResponse<IAdminQuizQuestion>> {
		return this.http.post<IAdminApiResponse<IAdminQuizQuestion>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes`,
			payload
		);
	}

	updateQuestion(
		subtopicId: number,
		questionId: number,
		questionText: string
	): Observable<IAdminApiResponse<IAdminQuizQuestion>> {
		return this.http.put<IAdminApiResponse<IAdminQuizQuestion>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}`,
			{ questionText }
		);
	}

	deleteQuestion(subtopicId: number, questionId: number): Observable<IAdminApiResponse<void>> {
		return this.http.delete<IAdminApiResponse<void>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}`
		);
	}

	listOptions(
		subtopicId: number,
		questionId: number
	): Observable<IAdminApiResponse<IAdminQuizOption[]>> {
		return this.http.get<IAdminApiResponse<IAdminQuizOption[]>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}/opcoes`
		);
	}

	createOption(
		subtopicId: number,
		questionId: number,
		payload: IAdminOptionCreatePayload
	): Observable<IAdminApiResponse<IAdminQuizOption>> {
		return this.http.post<IAdminApiResponse<IAdminQuizOption>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}/opcoes`,
			payload
		);
	}

	updateOption(
		subtopicId: number,
		questionId: number,
		optionId: number,
		payload: IAdminOptionUpdatePayload
	): Observable<IAdminApiResponse<IAdminQuizOption>> {
		return this.http.put<IAdminApiResponse<IAdminQuizOption>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}/opcoes/${optionId}`,
			payload
		);
	}

	deleteOption(
		subtopicId: number,
		questionId: number,
		optionId: number
	): Observable<IAdminApiResponse<void>> {
		return this.http.delete<IAdminApiResponse<void>>(
			`${this.apiUrl}/admin/licoes/${subtopicId}/questoes/${questionId}/opcoes/${optionId}`
		);
	}
}

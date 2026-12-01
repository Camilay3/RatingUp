import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { IGameEvent } from '../../interfaces/chess/IGameEvent';
import { IGameHistoryItem, ILeaderboardEntry, IPageResult } from '../../interfaces/chess/IGameHistory';
import { IGameState } from '../../interfaces/chess/IGameState';
import { IGameSummary } from '../../interfaces/chess/IGameSummary';
import { TimeControlCategory } from '../../interfaces/chess/ITimeControl';

@Injectable({ providedIn: 'root' })
export class GameService {
	private readonly apiUrl = `${environment.apiUrl}/games`;

	constructor(private http: HttpClient) {}

	// histórico das partidas finalizadas do usuário logado (paginado, filtro opcional por categoria)
	async getHistory(category: TimeControlCategory | null = null, page = 0, size = 5) {
		let params = new HttpParams().set('page', page).set('size', size);
		if (category) params = params.set('category', category);
		const raw = await firstValueFrom(this.http.get<any>(`${this.apiUrl}/history`, { params }));
		return this.toPage<IGameHistoryItem>(raw);
	}

	// ranking global por categoria (paginado)
	async getRanking(category: TimeControlCategory = 'RAPID', page = 0, size = 5) {
		const params = new HttpParams().set('category', category).set('page', page).set('size', size);
		const raw = await firstValueFrom(this.http.get<any>(`${this.apiUrl}/ranking`, { params }));
		return this.toPage<ILeaderboardEntry>(raw);
	}

	// aceita o Page do Spring tanto no formato plano quanto no formato { page: { ... } }
	private toPage<T>(raw: any): IPageResult<T> {
		const meta = raw?.page ?? raw ?? {};
		return {
			content: raw?.content ?? [],
			totalElements: meta.totalElements ?? 0,
			totalPages: meta.totalPages ?? 0,
			number: meta.number ?? 0,
		};
	}

	// sem argumento mantém o corpo {} (backend assume 10+0 / Rapid)
	createGame(timeControl?: { initialTimeSeconds: number; incrementSeconds: number }) {
		return firstValueFrom(this.http.post<IGameState>(this.apiUrl, timeControl ?? {}));
	}

	resign(gameId: number) {
		return firstValueFrom(this.http.post<IGameEvent>(`${this.apiUrl}/${gameId}/resign`, {}));
	}

	claimTimeout(gameId: number) {
		return firstValueFrom(this.http.post<IGameEvent>(`${this.apiUrl}/${gameId}/timeout`, {}));
	}

	joinGame(gameId: number) {
		return firstValueFrom(this.http.post<IGameState>(`${this.apiUrl}/${gameId}/join`, {}));
	}

	cancelGame(gameId: number) {
		return firstValueFrom(this.http.delete<void>(`${this.apiUrl}/${gameId}`));
	}

	listOpen() {
		return firstValueFrom(this.http.get<IGameSummary[]>(`${this.apiUrl}/open`));
	}

	listMine() {
		return firstValueFrom(this.http.get<IGameSummary[]>(`${this.apiUrl}/mine`));
	}

	getGame(gameId: number) {
		return firstValueFrom(this.http.get<IGameState>(`${this.apiUrl}/${gameId}`));
	}

	move(gameId: number, from: string, to: string, promotion?: string) {
		return firstValueFrom(
			this.http.post<IGameEvent>(`${this.apiUrl}/${gameId}/moves`, { from, to, promotion })
		);
	}
}

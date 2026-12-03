import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Client } from '@stomp/stompjs';
import { BehaviorSubject, firstValueFrom, Subject } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
	IMatchmakingNotification,
	IMatchmakingQueueResponse,
	MatchmakingConnectionState,
} from '../../interfaces/chess/IMatchmaking';

@Injectable({ providedIn: 'root' })
export class MatchmakingService {
	private readonly apiUrl = `${environment.apiUrl}/games/matchmaking`;
	private readonly wsUrl = environment.apiUrl.replace(/^http/, 'ws') + '/ws';

	private client?: Client;
	private readonly notificationsSubject = new Subject<IMatchmakingNotification>();
	private readonly connectionStateSubject = new BehaviorSubject<MatchmakingConnectionState>('IDLE');

	readonly notifications$ = this.notificationsSubject.asObservable();
	readonly connectionState$ = this.connectionStateSubject.asObservable();

	constructor(private http: HttpClient) {}

	joinQueue(timeControl: { initialTimeSeconds: number; incrementSeconds: number }) {
		return firstValueFrom(
			this.http.post<IMatchmakingQueueResponse>(`${this.apiUrl}/join`, timeControl)
		);
	}

	leaveQueue() {
		return firstValueFrom(this.http.delete<void>(`${this.apiUrl}/leave`));
	}

	async getStatus(): Promise<IMatchmakingQueueResponse | null> {
		const resp = await firstValueFrom(
			this.http.get<IMatchmakingQueueResponse>(`${this.apiUrl}/status`, { observe: 'response' })
		);
		return resp.status === 204 ? null : (resp.body ?? null);
	}

	connect(userId: number, onConnected?: () => void) {
		this.disconnect();
		this.connectionStateSubject.next('CONNECTING');

		const client = new Client({
			brokerURL: this.wsUrl,
			reconnectDelay: 3000,
			onConnect: () => {
				client.subscribe(`/topic/matchmaking/${userId}`, (msg) =>
					this.notificationsSubject.next(JSON.parse(msg.body))
				);
				this.connectionStateSubject.next('CONNECTED');
				onConnected?.();
			},
			onWebSocketClose: () => {
				if (this.client === client) {
					this.connectionStateSubject.next('RECONNECTING');
				}
			},
			onStompError: () => {
				if (this.client === client) {
					this.connectionStateSubject.next('ERROR');
				}
			},
			onWebSocketError: () => {
				if (this.client === client) {
					this.connectionStateSubject.next('ERROR');
				}
			},
		});

		this.client = client;
		client.activate();
	}

	disconnect() {
		const active = this.client;
		this.client = undefined;
		active?.deactivate();
		if (this.connectionStateSubject.value !== 'IDLE') {
			this.connectionStateSubject.next('IDLE');
		}
	}
}

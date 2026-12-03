import { Injectable } from '@angular/core';
import { Client } from '@stomp/stompjs';
import { BehaviorSubject, Subject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { IGameEvent } from '../../interfaces/chess/IGameEvent';

export type SocketConnectionState = 'IDLE' | 'CONNECTING' | 'CONNECTED' | 'RECONNECTING' | 'ERROR';

@Injectable({ providedIn: 'root' })
export class GameSocketService {
	private client?: Client;
	private readonly eventsSubject = new Subject<IGameEvent>();
	private readonly connectionStateSubject = new BehaviorSubject<SocketConnectionState>('IDLE');
	readonly events$ = this.eventsSubject.asObservable();
	readonly connectionState$ = this.connectionStateSubject.asObservable();

	// 'http://localhost:80/api' -> 'ws://localhost:80/api/ws' (e https -> wss)
	private readonly wsUrl = environment.apiUrl.replace(/^http/, 'ws') + '/ws';

	// onConnected roda depois de assinar o tópico, em toda (re)conexão
	connect(gameId: number, onConnected?: () => void) {
		this.disconnect();
		this.connectionStateSubject.next('CONNECTING');

		const client = new Client({
			brokerURL: this.wsUrl,
			reconnectDelay: 3000,
			onConnect: () => {
				client.subscribe(`/topic/game/${gameId}`, msg =>
					this.eventsSubject.next(JSON.parse(msg.body))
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

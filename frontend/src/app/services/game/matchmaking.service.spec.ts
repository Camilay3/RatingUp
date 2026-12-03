jest.mock('@stomp/stompjs', () => ({ Client: jest.fn() }));

import { HttpClient, HttpResponse } from '@angular/common/http';
import { Client } from '@stomp/stompjs';
import { of } from 'rxjs';
import { MatchmakingService } from './matchmaking.service';
import { MatchmakingConnectionState } from '../../interfaces/chess/IMatchmaking';

describe('MatchmakingService', () => {
	let http: { post: jest.Mock; delete: jest.Mock; get: jest.Mock };
	let clients: { activate: jest.Mock; deactivate: jest.Mock; subscribe: jest.Mock }[];
	let configs: any[];
	let service: MatchmakingService;

	beforeEach(() => {
		http = {
			post: jest.fn(),
			delete: jest.fn(),
			get: jest.fn(),
		};
		clients = [];
		configs = [];
		(Client as unknown as jest.Mock).mockImplementation((config: any) => {
			const client = { activate: jest.fn(), deactivate: jest.fn(), subscribe: jest.fn() };
			clients.push(client);
			configs.push(config);
			return client;
		});
		service = new MatchmakingService(http as unknown as HttpClient);
	});

	it('joins, checks status, and leaves matchmaking queue via HTTP', async () => {
		const queueResp = { queueEntryId: 5, status: 'WAITING' };
		http.post.mockReturnValue(of(queueResp));
		http.get
			.mockReturnValueOnce(of(new HttpResponse({ status: 200, body: queueResp })))
			.mockReturnValueOnce(of(new HttpResponse({ status: 204, body: null })));
		http.delete.mockReturnValue(of(undefined));

		await expect(service.joinQueue({ initialTimeSeconds: 300, incrementSeconds: 2 })).resolves.toEqual(
			queueResp
		);
		await expect(service.getStatus()).resolves.toEqual(queueResp);
		await expect(service.getStatus()).resolves.toBeNull();
		await expect(service.leaveQueue()).resolves.toBeUndefined();

		expect(http.post).toHaveBeenCalledWith(expect.stringMatching(/\/games\/matchmaking\/join$/), {
			initialTimeSeconds: 300,
			incrementSeconds: 2,
		});
		expect(http.delete).toHaveBeenCalledWith(expect.stringMatching(/\/games\/matchmaking\/leave$/));
	});

	it('manages STOMP subscription, connection states, notifications, and disconnect', async () => {
		const states: MatchmakingConnectionState[] = [];
		const notifications: any[] = [];
		const onConnected = jest.fn();

		service.connectionState$.subscribe((state) => states.push(state));
		service.notifications$.subscribe((notif) => notifications.push(notif));

		service.connect(42, onConnected);
		expect(clients[0].activate).toHaveBeenCalled();

		configs[0].onConnect();
		expect(clients[0].subscribe).toHaveBeenCalledWith('/topic/matchmaking/42', expect.any(Function));
		expect(onConnected).toHaveBeenCalled();

		const handler = clients[0].subscribe.mock.calls[0][1];
		handler({
			body: JSON.stringify({
				type: 'MATCH_FOUND',
				gameId: 99,
				opponentNickname: 'Tal',
			}),
		});
		expect(notifications).toEqual([{ type: 'MATCH_FOUND', gameId: 99, opponentNickname: 'Tal' }]);

		configs[0].onWebSocketClose();
		configs[0].onStompError();
		configs[0].onWebSocketError();
		service.disconnect();

		// Reconectar e disparar callbacks do client antigo não deve alterar o estado atual
		service.connect(42);
		configs[1].onWebSocketClose();
		configs[1].onStompError();
		configs[1].onWebSocketError();

		service.connect(99);
		configs[1].onWebSocketClose();
		configs[1].onStompError();
		configs[1].onWebSocketError();

		expect(clients[0].deactivate).toHaveBeenCalled();
		expect(states).toEqual([
			'IDLE',
			'CONNECTING',
			'CONNECTED',
			'RECONNECTING',
			'ERROR',
			'ERROR',
			'IDLE',
			'CONNECTING',
			'RECONNECTING',
			'ERROR',
			'ERROR',
			'IDLE',
			'CONNECTING',
		]);

		http.get.mockReturnValueOnce(of(new HttpResponse({ status: 200, body: null })));
		await expect(service.getStatus()).resolves.toBeNull();
	});
});

import { TimeControlCategory } from './ITimeControl';

export type MatchmakingStatus = 'WAITING' | 'MATCHED' | 'CANCELLED' | 'EXPIRED';

export type MatchmakingConnectionState =
	| 'IDLE'
	| 'CONNECTING'
	| 'CONNECTED'
	| 'RECONNECTING'
	| 'ERROR';

export interface IMatchmakingQueueResponse {
	queueEntryId: number;
	status: MatchmakingStatus;
	initialTimeSeconds: number;
	incrementSeconds: number;
	timeControlCategory: TimeControlCategory;
	rating: number;
	matchedGameId: number | null;
	joinedAt: string;
}

export interface IMatchmakingNotification {
	type: 'MATCH_FOUND' | 'QUEUE_EXPIRED';
	queueEntryId: number;
	gameId: number | null;
	status: MatchmakingStatus;
	myColor: 'WHITE' | 'BLACK' | null;
	opponentNickname: string | null;
	opponentAvatarUrl: string | null;
	timeControlCategory: TimeControlCategory;
	initialTimeSeconds: number;
	incrementSeconds: number;
}

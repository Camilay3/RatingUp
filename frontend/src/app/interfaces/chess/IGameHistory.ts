import { GameEndReason, GameResult } from './IGameEvent';
import { SkillLevel } from './IPlayerRating';
import { TimeControlCategory } from './ITimeControl';

export interface IPageResult<T> {
	content: T[];
	totalElements: number;
	totalPages: number;
	number: number;
}

export interface IGameHistoryItem {
	gameId: number;
	opponentId: number | null;
	opponentNickname: string;
	myColor: 'WHITE' | 'BLACK';
	result: GameResult | null;
	endReason: GameEndReason | null;
	timeControlCategory: TimeControlCategory;
	initialTimeSeconds: number;
	incrementSeconds: number;
	myRatingBefore: number | null;
	myRatingChange: number | null;
	moveNumber: number;
	startedAt: string | null;
	finishedAt: string | null;
}

export interface ILeaderboardEntry {
	rank: number;
	userId: number;
	nickname: string;
	avatarUrl: string | null;
	rating: number;
	gamesPlayed: number;
	wins: number;
	losses: number;
	draws: number;
	skillLevel: SkillLevel;
}

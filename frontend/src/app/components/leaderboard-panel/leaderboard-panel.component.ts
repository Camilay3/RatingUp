import { Component, inject, input, output } from '@angular/core';
import { environment } from '../../../environments/environment';
import { ILeaderboardEntry } from '../../interfaces/chess/IGameHistory';
import { SkillLevel } from '../../interfaces/chess/IPlayerRating';
import { TimeControlCategory } from '../../interfaces/chess/ITimeControl';
import { TimeControlService } from '../../services/chess/time-control.service';
import { RatingService } from '../../services/game/rating.service';

// Bloco "Ranking" (um card por jogador, por tipo de partida). Usado no lobby.
@Component({
	selector: 'app-leaderboard-panel',
	standalone: true,
	templateUrl: './leaderboard-panel.component.html',
	styleUrl: './leaderboard-panel.component.scss',
})
export class LeaderboardPanelComponent {
	private readonly ratingService = inject(RatingService);
	private readonly timeControlService = inject(TimeControlService);

	entries = input<ILeaderboardEntry[]>([]);
	page = input<number>(0);
	totalPages = input<number>(0);
	category = input<TimeControlCategory>('RAPID');
	myUserId = input<number | null>(null);
	isLoading = input<boolean>(false);
	error = input<boolean>(false);

	pageChange = output<number>();
	categoryChange = output<TimeControlCategory>();
	retry = output<void>();

	readonly categories: TimeControlCategory[] = ['BULLET', 'BLITZ', 'RAPID', 'CLASSICAL'];

	categoryLabel(category: TimeControlCategory): string {
		return this.timeControlService.categoryLabel(category);
	}

	skillLabel(level: SkillLevel): string {
		return this.ratingService.skillLabel(level);
	}

	avatarSrc(entry: ILeaderboardEntry): string {
		return entry.avatarUrl ? `${environment.apiUrl}${entry.avatarUrl}` : '/userDefault.webp';
	}

	onAvatarError(event: Event) {
		const img = event.target as HTMLImageElement | null;
		if (img && !img.src.endsWith('/userDefault.webp')) {
			img.src = '/userDefault.webp';
		}
	}
}

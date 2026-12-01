import { Component, inject, input, output } from '@angular/core';
import { DatePipe } from '@angular/common';
import { GameEndReason } from '../../interfaces/chess/IGameEvent';
import { IGameHistoryItem } from '../../interfaces/chess/IGameHistory';
import { TimeControlCategory } from '../../interfaces/chess/ITimeControl';
import { TimeControlService } from '../../services/chess/time-control.service';
import { TimeControlBadgeComponent } from '../time-control-badge/time-control-badge.component';

type Outcome = 'WIN' | 'LOSS' | 'DRAW';

const REASON_LABELS: Record<GameEndReason, string> = {
	CHECKMATE: 'Xeque-mate',
	RESIGNATION: 'Desistência',
	DRAW_BY_RULE: 'Empate por regra',
	TIMEOUT: 'Tempo esgotado',
	ABANDONMENT: 'Abandono',
	DRAW_AGREEMENT: 'Acordo de empate',
};

// Bloco "Histórico de partidas" (um card por partida finalizada). Usado no lobby.
@Component({
	selector: 'app-history-panel',
	standalone: true,
	imports: [DatePipe, TimeControlBadgeComponent],
	templateUrl: './history-panel.component.html',
	styleUrl: './history-panel.component.scss',
})
export class HistoryPanelComponent {
	private readonly timeControlService = inject(TimeControlService);

	items = input<IGameHistoryItem[]>([]);
	page = input<number>(0);
	totalPages = input<number>(0);
	category = input<TimeControlCategory | null>(null);
	isLoading = input<boolean>(false);
	error = input<boolean>(false);

	pageChange = output<number>();
	categoryChange = output<TimeControlCategory | null>();
	retry = output<void>();

	readonly categories: (TimeControlCategory | null)[] = [null, 'BULLET', 'BLITZ', 'RAPID', 'CLASSICAL'];

	categoryLabel(category: TimeControlCategory | null): string {
		return category ? this.timeControlService.categoryLabel(category) : 'Todas';
	}

	outcomeOf(item: IGameHistoryItem): Outcome {
		if (item.result === 'WHITE_WINS') return item.myColor === 'WHITE' ? 'WIN' : 'LOSS';
		if (item.result === 'BLACK_WINS') return item.myColor === 'BLACK' ? 'WIN' : 'LOSS';
		return 'DRAW';
	}

	outcomeLabel(item: IGameHistoryItem): string {
		const outcome = this.outcomeOf(item);
		return outcome === 'WIN' ? 'Vitória' : outcome === 'LOSS' ? 'Derrota' : 'Empate';
	}

	reasonLabel(item: IGameHistoryItem): string {
		return item.endReason ? REASON_LABELS[item.endReason] ?? item.endReason : '';
	}

	categoryText(item: IGameHistoryItem): string {
		return this.timeControlService.categoryLabel(item.timeControlCategory);
	}
}

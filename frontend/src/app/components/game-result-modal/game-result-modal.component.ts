import { Component, computed, input, output } from '@angular/core';
import { GameEndReason } from '../../interfaces/chess/IGameEvent';
import { AchievementsUnlocked } from '../achievements/achievements-unlocked/achievements-unlocked/achievements-unlocked';
import { TimeControlBadgeComponent } from '../time-control-badge/time-control-badge.component';

@Component({
	selector: 'app-game-result-modal',
	standalone: true,
	imports: [TimeControlBadgeComponent, AchievementsUnlocked],
	templateUrl: './game-result-modal.component.html',
	styleUrl: './game-result-modal.component.scss',
})
export class GameResultModalComponent {
	outcome = input<'WIN' | 'LOSS' | 'DRAW'>('DRAW');
	endReason = input<GameEndReason | null>(null);
	myNickname = input<string>('Você');
	opponentNickname = input<string>('Adversário');
	myColor = input<'white' | 'black'>('white');
	myRating = input<number | null>(null);
	opponentRating = input<number | null>(null);
	myRatingChange = input<number | null>(null);
	opponentRatingChange = input<number | null>(null);
	myMovesCount = input<number>(0);
	opponentMovesCount = input<number>(0);
	myMaterialAdvantage = input<number>(0);
	opponentMaterialAdvantage = input<number>(0);
	categoryLabel = input<string>('');
	initialSeconds = input<number>(600);
	incrementSeconds = input<number>(0);

	playAgain = output<void>();
	goToLobby = output<void>();
	goToProfile = output<void>();
	close = output<void>();

	readonly headline = computed(() => {
		if (this.outcome() === 'WIN') return 'Vitória!';
		if (this.outcome() === 'LOSS') return 'Derrota';
		return 'Empate';
	});

	readonly reasonLabel = computed(() => {
		const win = this.outcome() === 'WIN';
		switch (this.endReason()) {
			case 'CHECKMATE':
				return 'Xeque-mate';
			case 'TIMEOUT':
				return 'Tempo esgotado';
			case 'RESIGNATION':
				return win ? 'O adversário desistiu' : 'Você desistiu';
			case 'ABANDONMENT':
				return win ? 'O adversário abandonou a partida' : 'Encerrada por abandono';
			case 'DRAW_BY_RULE':
				return 'Empate por regra';
			case 'DRAW_AGREEMENT':
				return 'Acordo de empate';
			default:
				return 'Partida encerrada';
		}
	});

	readonly myScoreText = computed(() => {
		if (this.outcome() === 'WIN') return '1';
		if (this.outcome() === 'LOSS') return '0';
		return '½';
	});

	readonly opponentScoreText = computed(() => {
		if (this.outcome() === 'WIN') return '0';
		if (this.outcome() === 'LOSS') return '1';
		return '½';
	});

	readonly myRatingBefore = computed(() => {
		const current = this.myRating();
		const delta = this.myRatingChange();
		return current != null && delta != null ? current - delta : null;
	});

	readonly materialSummary = computed(() => {
		if (this.myMaterialAdvantage() > 0) return `+${this.myMaterialAdvantage()} pts a seu favor`;
		if (this.opponentMaterialAdvantage() > 0)
			return `-${this.opponentMaterialAdvantage()} pts contra você`;
		return 'Equilibrado';
	});
}

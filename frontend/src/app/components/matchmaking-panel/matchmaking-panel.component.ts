import { Component, computed, input, output } from '@angular/core';
import { MatchmakingConnectionState } from '../../interfaces/chess/IMatchmaking';
import { TimeControlBadgeComponent } from '../time-control-badge/time-control-badge.component';

@Component({
	selector: 'app-matchmaking-panel',
	standalone: true,
	imports: [TimeControlBadgeComponent],
	templateUrl: './matchmaking-panel.component.html',
	styleUrl: './matchmaking-panel.component.scss',
})
export class MatchmakingPanelComponent {
	mode = input<'SEARCHING' | 'MATCHED' | 'EXPIRED' | 'ERROR'>('SEARCHING');
	connectionState = input<MatchmakingConnectionState>('CONNECTED');
	elapsedSeconds = input<number>(0);
	categoryLabel = input<string>('Rápido');
	initialSeconds = input<number>(600);
	incrementSeconds = input<number>(0);
	myNickname = input<string>('Você');
	myAvatarSrc = input<string>('/userDefault.webp');
	opponentNickname = input<string>('Adversário');
	opponentAvatarSrc = input<string>('/userDefault.webp');
	myColor = input<'WHITE' | 'BLACK' | null>(null);
	errorMessage = input<string>('');
	isCancelling = input<boolean>(false);

	cancel = output<void>();
	retry = output<void>();
	close = output<void>();
	enterNow = output<void>();

	readonly formattedElapsed = computed(() => {
		const total = Math.max(0, Math.floor(this.elapsedSeconds()));
		const mins = Math.floor(total / 60);
		const secs = total % 60;
		return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
	});

	readonly colorLabel = computed(() => {
		if (this.myColor() === 'WHITE') return 'Você joga de Brancas';
		if (this.myColor() === 'BLACK') return 'Você joga de Pretas';
		return 'Preparando tabuleiro...';
	});

	onAvatarError(event: Event) {
		const img = event.target as HTMLImageElement | null;
		if (img && !img.src.endsWith('/userDefault.webp')) {
			img.src = '/userDefault.webp';
		}
	}
}

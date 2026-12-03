import { Injectable } from '@angular/core';

export type ChessSoundType = 'move' | 'capture' | 'check' | 'checkmate';

const SOUND_PATHS: Record<ChessSoundType, string> = {
	move: '/chess/sounds/move.wav',
	capture: '/chess/sounds/capture.wav',
	check: '/chess/sounds/check.wav',
	checkmate: '/chess/sounds/checkmate.wav',
};

@Injectable({
	providedIn: 'root',
})
export class ChessAudioService {
	private readonly sounds = new Map<ChessSoundType, HTMLAudioElement>();

	constructor() {
		if (typeof Audio === 'undefined') return;

		(Object.entries(SOUND_PATHS) as [ChessSoundType, string][]).forEach(([type, src]) => {
			const audio = new Audio(src);
			audio.preload = 'auto';
			this.sounds.set(type, audio);
		});
	}

	resolveMoveSound(boardStatus?: string | null, capture?: boolean | null): ChessSoundType {
		if (boardStatus === 'CHECKMATE') return 'checkmate';
		if (boardStatus === 'CHECK') return 'check';
		if (capture) return 'capture';
		return 'move';
	}

	playMoveSound(options: { boardStatus?: string | null; capture?: boolean | null }): ChessSoundType {
		const sound = this.resolveMoveSound(options.boardStatus, options.capture);
		this.play(sound);
		return sound;
	}

	play(sound: ChessSoundType): void {
		const baseAudio = this.sounds.get(sound);
		if (!baseAudio) return;

		try {
			baseAudio.currentTime = 0;
			const result = baseAudio.play();
			if (result && typeof result.catch === 'function') {
				result.catch(() => {});
			}
		} catch {
			// Ignora restrições de autoplay ou ambientes sem suporte de áudio
		}
	}
}

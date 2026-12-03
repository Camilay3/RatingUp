import { ChessAudioService } from './chess-audio.service';

describe('ChessAudioService', () => {
	const originalAudio = globalThis.Audio;

	afterEach(() => {
		globalThis.Audio = originalAudio;
		jest.restoreAllMocks();
	});

	it('resolves move sounds with priority CHECKMATE > CHECK > CAPTURE > MOVE', () => {
		const service = new ChessAudioService();

		expect(service.resolveMoveSound('CHECKMATE', true)).toBe('checkmate');
		expect(service.resolveMoveSound('CHECKMATE', false)).toBe('checkmate');
		expect(service.resolveMoveSound('CHECK', true)).toBe('check');
		expect(service.resolveMoveSound('CHECK', false)).toBe('check');
		expect(service.resolveMoveSound('NORMAL', true)).toBe('capture');
		expect(service.resolveMoveSound('NORMAL', false)).toBe('move');
		expect(service.resolveMoveSound(null, undefined)).toBe('move');
	});

	it('preloads audio elements, plays matching sound, and ignores rejected play promises', () => {
		const playMock = jest.fn().mockRejectedValue(new Error('autoplay blocked'));
		const instances: Array<{ preload: string; currentTime: number; play: jest.Mock; src: string }> = [];

		globalThis.Audio = jest.fn((src: string) => {
			const inst = { src, preload: '', currentTime: 5, play: playMock };
			instances.push(inst);
			return inst as unknown as HTMLAudioElement;
		}) as unknown as typeof Audio;

		const service = new ChessAudioService();
		expect(instances).toHaveLength(4);
		expect(instances.map((i) => i.src)).toEqual([
			'/chess/sounds/move.wav',
			'/chess/sounds/capture.wav',
			'/chess/sounds/check.wav',
			'/chess/sounds/checkmate.wav',
		]);

		const played = service.playMoveSound({ boardStatus: 'CHECK', capture: true });
		expect(played).toBe('check');
		expect(instances[2].currentTime).toBe(0);
		expect(playMock).toHaveBeenCalledTimes(1);
	});
});

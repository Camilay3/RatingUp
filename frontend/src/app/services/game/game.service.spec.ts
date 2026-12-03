import { of } from 'rxjs';
import { GameService } from './game.service';

describe('GameService', () => {
	let http: { get: jest.Mock; post: jest.Mock; delete: jest.Mock };
	let service: GameService;

	beforeEach(() => {
		http = {
			get: jest.fn().mockReturnValue(of('get')),
			post: jest.fn().mockReturnValue(of('post')),
			delete: jest.fn().mockReturnValue(of('delete')),
		};
		service = new GameService(http as any);
	});

	it('creates, joins and cancels games', async () => {
		await expect(service.createGame()).resolves.toBe('post');
		expect(http.post).toHaveBeenCalledWith(expect.stringMatching(/\/games$/), {});

		await expect(service.joinGame(4)).resolves.toBe('post');
		expect(http.post).toHaveBeenCalledWith(expect.stringContaining('/games/4/join'), {});

		await expect(service.cancelGame(4)).resolves.toBe('delete');
		expect(http.delete).toHaveBeenCalledWith(expect.stringMatching(/\/games\/4$/));
	});

	it('lists and loads games', async () => {
		await service.listOpen();
		expect(http.get).toHaveBeenCalledWith(expect.stringContaining('/games/open'));

		await service.listMine();
		expect(http.get).toHaveBeenCalledWith(expect.stringContaining('/games/mine'));

		await service.getGame(9);
		expect(http.get).toHaveBeenCalledWith(expect.stringMatching(/\/games\/9$/));
	});

	it('sends a move with optional promotion', async () => {
		await service.move(3, 'e7', 'e8', 'q');
		expect(http.post).toHaveBeenCalledWith(expect.stringContaining('/games/3/moves'), {
			from: 'e7',
			to: 'e8',
			promotion: 'q',
		});
	});

	it('claims the timeout of a game', async () => {
		await expect(service.claimTimeout(8)).resolves.toBe('post');
		expect(http.post).toHaveBeenCalledWith(expect.stringContaining('/games/8/timeout'), {});
	});

	it('loads the history with optional category and normalizes both page formats', async () => {
		http.get.mockReturnValueOnce(of({ content: [{ gameId: 1 }], totalElements: 7, totalPages: 2, number: 1 }));
		const flat = await service.getHistory('BLITZ', 1, 5);

		expect(flat).toEqual({ content: [{ gameId: 1 }], totalElements: 7, totalPages: 2, number: 1 });
		const [url, options] = http.get.mock.calls.at(-1)!;
		expect(url).toContain('/games/history');
		expect(options.params.get('category')).toBe('BLITZ');
		expect(options.params.get('page')).toBe('1');
		expect(options.params.get('size')).toBe('5');

		http.get.mockReturnValueOnce(of({ content: [], page: { totalElements: 3, totalPages: 1, number: 0 } }));
		await expect(service.getHistory()).resolves.toEqual({ content: [], totalElements: 3, totalPages: 1, number: 0 });
		expect(http.get.mock.calls.at(-1)![1].params.has('category')).toBe(false);
	});

	it('loads the ranking of a category and falls back to an empty page', async () => {
		http.get.mockReturnValueOnce(of(null));

		await expect(service.getRanking('RAPID')).resolves.toEqual({ content: [], totalElements: 0, totalPages: 0, number: 0 });
		const [url, options] = http.get.mock.calls.at(-1)!;
		expect(url).toContain('/games/ranking');
		expect(options.params.get('category')).toBe('RAPID');
	});
});

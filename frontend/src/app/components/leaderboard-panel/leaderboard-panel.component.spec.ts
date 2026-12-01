import { TestBed } from '@angular/core/testing';
import { ILeaderboardEntry } from '../../interfaces/chess/IGameHistory';
import { TimeControlService } from '../../services/chess/time-control.service';
import { RatingService } from '../../services/game/rating.service';
import { LeaderboardPanelComponent } from './leaderboard-panel.component';

const entry = (over: Partial<ILeaderboardEntry> = {}): ILeaderboardEntry => ({
	rank: 1,
	userId: 5,
	nickname: 'Morphy',
	avatarUrl: '/avatars/morphy.png',
	rating: 1450,
	gamesPlayed: 12,
	wins: 10,
	losses: 1,
	draws: 1,
	skillLevel: 'INTERMEDIATE',
	...over,
});

describe('LeaderboardPanelComponent', () => {
	beforeEach(() => {
		TestBed.configureTestingModule({
			providers: [
				{ provide: RatingService, useValue: new RatingService({} as any, new TimeControlService()) },
			],
		});
	});

	const render = (inputs: Record<string, unknown>) => {
		const fixture = TestBed.createComponent(LeaderboardPanelComponent);
		Object.entries(inputs).forEach(([k, v]) => fixture.componentRef.setInput(k, v));
		fixture.detectChanges();
		return { fixture, el: fixture.nativeElement as HTMLElement };
	};

	it('renders rank, nickname, skill level, rating and highlights the logged user', () => {
		const { el } = render({
			entries: [entry(), entry({ rank: 4, userId: 9, nickname: 'Tal', avatarUrl: null, rating: 900, skillLevel: 'NOVICE' })],
			myUserId: 9,
		});

		const cards = Array.from(el.querySelectorAll('.card'));
		expect(cards).toHaveLength(2);
		expect(cards[0].classList).toContain('podio');
		expect(cards[0].querySelector('.posicao')?.textContent).toContain('#1');
		expect(cards[0].querySelector('.rating')?.textContent).toContain('1450');
		expect(cards[0].textContent).toContain('Intermediário');
		expect(cards[1].classList).toContain('eu');
		expect(cards[1].classList).not.toContain('podio');
		expect(cards[1].textContent).toContain('(você)');
		expect(cards[0].querySelector('img')?.getAttribute('src')).toContain('/avatars/morphy.png');
		expect(cards[1].querySelector('img')?.getAttribute('src')).toBe('/userDefault.webp');
	});

	it('falls back to the default avatar when the image fails to load', () => {
		const { el } = render({ entries: [entry()] });
		const img = el.querySelector('img') as HTMLImageElement;

		img.dispatchEvent(new Event('error'));
		expect(img.src).toContain('/userDefault.webp');
	});

	it('shows loading, empty and error states', () => {
		expect(render({ isLoading: true }).el.querySelector('.vazio')?.textContent).toContain('Carregando');
		expect(render({}).el.querySelector('.vazio')?.textContent).toContain('Ainda não há jogadores');

		const { fixture, el } = render({ error: true });
		const retry = jest.spyOn(fixture.componentInstance.retry, 'emit');
		expect(el.querySelector('.vazio')?.textContent).toContain('Não foi possível');
		(el.querySelector('.vazio + button') as HTMLButtonElement).click();
		expect(retry).toHaveBeenCalled();
	});

	it('emits category and page changes', () => {
		const { fixture, el } = render({ entries: [entry()], page: 0, totalPages: 2, category: 'RAPID' });
		const category = jest.spyOn(fixture.componentInstance.categoryChange, 'emit');
		const page = jest.spyOn(fixture.componentInstance.pageChange, 'emit');

		const chips = Array.from(el.querySelectorAll('.filtros button')) as HTMLButtonElement[];
		expect(chips).toHaveLength(4);
		expect(chips[2].classList).not.toContain('outline');
		chips[0].click();
		expect(category).toHaveBeenCalledWith('BULLET');

		const [prev, next] = Array.from(el.querySelectorAll('.paginacao button')) as HTMLButtonElement[];
		expect(prev.disabled).toBe(true);
		next.click();
		expect(page).toHaveBeenCalledWith(1);
	});
});

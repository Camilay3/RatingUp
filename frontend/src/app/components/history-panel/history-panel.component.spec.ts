import { TestBed } from '@angular/core/testing';
import { IGameHistoryItem } from '../../interfaces/chess/IGameHistory';
import { HistoryPanelComponent } from './history-panel.component';

const item = (over: Partial<IGameHistoryItem> = {}): IGameHistoryItem => ({
	gameId: 1,
	opponentId: 2,
	opponentNickname: 'Tal',
	myColor: 'WHITE',
	result: 'WHITE_WINS',
	endReason: 'CHECKMATE',
	timeControlCategory: 'BLITZ',
	initialTimeSeconds: 300,
	incrementSeconds: 0,
	myRatingBefore: 400,
	myRatingChange: 18,
	moveNumber: 32,
	startedAt: '2026-12-01T10:00:00',
	finishedAt: '2026-12-01T10:10:00',
	...over,
});

describe('HistoryPanelComponent', () => {
	const render = (inputs: Record<string, unknown>) => {
		const fixture = TestBed.createComponent(HistoryPanelComponent);
		Object.entries(inputs).forEach(([k, v]) => fixture.componentRef.setInput(k, v));
		fixture.detectChanges();
		return { fixture, el: fixture.nativeElement as HTMLElement };
	};

	it('renders win, loss and draw cards from the user perspective', () => {
		const { el } = render({
			items: [
				item({ gameId: 1 }),
				item({ gameId: 2, myColor: 'BLACK', result: 'WHITE_WINS', endReason: 'TIMEOUT', myRatingChange: -12 }),
				item({ gameId: 3, result: 'DRAW', endReason: 'DRAW_BY_RULE', myRatingChange: 0 }),
			],
		});

		const cards = Array.from(el.querySelectorAll('.card'));
		expect(cards).toHaveLength(3);
		expect(cards[0].classList).toContain('vitoria');
		expect(cards[0].querySelector('.resultado')?.textContent).toContain('Vitória');
		expect(cards[0].textContent).toContain('Xeque-mate');
		expect(cards[0].querySelector('.delta')?.textContent?.trim()).toBe('Rating +18');
		expect(cards[1].classList).toContain('derrota');
		expect(cards[1].querySelector('.delta')?.classList).toContain('negativo');
		expect(cards[1].textContent).toContain('Tempo esgotado');
		expect(cards[2].querySelector('.resultado')?.textContent).toContain('Empate');
		expect(cards[0].textContent).toContain('vs Tal');
	});

	it('shows loading, empty and error states', () => {
		expect(render({ isLoading: true }).el.querySelector('.vazio')?.textContent).toContain('Carregando');
		expect(render({}).el.querySelector('.vazio')?.textContent).toContain('ainda não finalizou');
		expect(render({ category: 'BLITZ' }).el.querySelector('.vazio')?.textContent).toContain('neste tipo');

		const { fixture, el } = render({ error: true });
		const retry = jest.spyOn(fixture.componentInstance.retry, 'emit');
		expect(el.querySelector('.vazio')?.textContent).toContain('Não foi possível');
		(el.querySelector('.vazio + button') as HTMLButtonElement).click();
		expect(retry).toHaveBeenCalled();
	});

	it('emits category and page changes', () => {
		const { fixture, el } = render({ items: [item()], page: 1, totalPages: 3, category: null });
		const category = jest.spyOn(fixture.componentInstance.categoryChange, 'emit');
		const page = jest.spyOn(fixture.componentInstance.pageChange, 'emit');

		const chips = Array.from(el.querySelectorAll('.filtros button')) as HTMLButtonElement[];
		expect(chips.map((c) => c.textContent?.trim())).toEqual(['Todas', 'Bullet', 'Blitz', 'Rapid', 'Clássico']);
		chips[2].click();
		expect(category).toHaveBeenCalledWith('BLITZ');

		const [prev, next] = Array.from(el.querySelectorAll('.paginacao button')) as HTMLButtonElement[];
		expect(el.querySelector('.paginacao span')?.textContent).toContain('Página 2 de 3');
		prev.click();
		next.click();
		expect(page).toHaveBeenNthCalledWith(1, 0);
		expect(page).toHaveBeenNthCalledWith(2, 2);
	});

	it('hides pagination with a single page', () => {
		expect(render({ items: [item()], totalPages: 1 }).el.querySelector('.paginacao')).toBeNull();
	});

	it('handles BLACK_WINS outcomes and empty or unknown end reasons', () => {
		const { fixture } = render({ items: [] });
		const component = fixture.componentInstance;

		expect(component.outcomeOf(item({ result: 'BLACK_WINS', myColor: 'BLACK' }))).toBe('WIN');
		expect(component.outcomeLabel(item({ result: 'BLACK_WINS', myColor: 'WHITE' }))).toBe('Derrota');
		expect(component.reasonLabel(item({ endReason: null }))).toBe('');
		expect(component.reasonLabel(item({ endReason: 'CUSTOM' as any }))).toBe('CUSTOM');
	});
});

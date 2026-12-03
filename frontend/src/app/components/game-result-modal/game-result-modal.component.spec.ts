import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AchievementNotifierService } from '../../services/achievements/achievements-notifier.service';
import { GameResultModalComponent } from './game-result-modal.component';

describe('GameResultModalComponent', () => {
	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [GameResultModalComponent],
			providers: [
				{
					provide: AchievementNotifierService,
					useValue: {
						pending: signal([]).asReadonly(),
						clear: jest.fn(),
					},
				},
			],
		}).compileComponents();
	});

	it('renders victory scoreboard, rating balance, performance summary and emits action events', () => {
		const fixture = TestBed.createComponent(GameResultModalComponent);
		const component = fixture.componentInstance;
		const playAgainSpy = jest.spyOn(component.playAgain, 'emit');
		const lobbySpy = jest.spyOn(component.goToLobby, 'emit');
		const profileSpy = jest.spyOn(component.goToProfile, 'emit');
		const closeSpy = jest.spyOn(component.close, 'emit');

		fixture.componentRef.setInput('outcome', 'WIN');
		fixture.componentRef.setInput('endReason', 'CHECKMATE');
		fixture.componentRef.setInput('myNickname', 'Ada');
		fixture.componentRef.setInput('opponentNickname', 'Tal');
		fixture.componentRef.setInput('myRating', 1218);
		fixture.componentRef.setInput('opponentRating', 1232);
		fixture.componentRef.setInput('myRatingChange', 18);
		fixture.componentRef.setInput('myMovesCount', 22);
		fixture.componentRef.setInput('opponentMovesCount', 21);
		fixture.componentRef.setInput('myMaterialAdvantage', 5);
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.querySelector('.result-card')?.classList).toContain('win');
		expect(el.querySelector('#result-headline')?.textContent).toContain('Vitória!');
		expect(el.querySelector('.score-center')?.textContent?.replace(/\s+/g, '')).toBe('1×0');
		expect(el.querySelector('.before-after')?.textContent).toContain('1200 → 1218');
		expect(el.querySelector('.delta-pill')?.textContent?.trim()).toBe('+18');
		expect(el.textContent).toContain('+5 pts a seu favor');

		const actionButtons = Array.from(el.querySelectorAll('.result-actions button')) as HTMLButtonElement[];
		actionButtons[0].click();
		actionButtons[1].click();
		actionButtons[2].click();
		actionButtons[3].click();

		expect(playAgainSpy).toHaveBeenCalled();
		expect(lobbySpy).toHaveBeenCalled();
		expect(profileSpy).toHaveBeenCalled();
		expect(closeSpy).toHaveBeenCalled();
	});

	it('renders loss and draw states with negative delta and balanced score', () => {
		const fixture = TestBed.createComponent(GameResultModalComponent);

		fixture.componentRef.setInput('outcome', 'LOSS');
		fixture.componentRef.setInput('endReason', 'TIMEOUT');
		fixture.componentRef.setInput('myRating', 1186);
		fixture.componentRef.setInput('myRatingChange', -14);
		fixture.componentRef.setInput('opponentMaterialAdvantage', 3);
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.querySelector('.result-card')?.classList).toContain('loss');
		expect(el.querySelector('#result-headline')?.textContent).toContain('Derrota');
		expect(el.querySelector('.delta-pill')?.classList).toContain('neg');
		expect(el.textContent).toContain('-3 pts contra você');

		fixture.componentRef.setInput('outcome', 'DRAW');
		fixture.componentRef.setInput('endReason', 'DRAW_BY_RULE');
		fixture.componentRef.setInput('opponentMaterialAdvantage', 0);
		fixture.detectChanges();

		expect(el.querySelector('#result-headline')?.textContent).toContain('Empate');
		expect(el.querySelector('.score-center')?.textContent?.replace(/\s+/g, '')).toBe('½×½');
		expect(el.textContent).toContain('Equilibrado');
	});

	it('formats all remaining end reasons and handles null ratings', () => {
		const fixture = TestBed.createComponent(GameResultModalComponent);
		const component = fixture.componentInstance;

		expect(component.myRatingBefore()).toBeNull();

		fixture.componentRef.setInput('outcome', 'WIN');
		fixture.componentRef.setInput('endReason', 'RESIGNATION');
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('O adversário desistiu');

		fixture.componentRef.setInput('outcome', 'LOSS');
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('Você desistiu');

		fixture.componentRef.setInput('outcome', 'WIN');
		fixture.componentRef.setInput('endReason', 'ABANDONMENT');
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('O adversário abandonou a partida');

		fixture.componentRef.setInput('outcome', 'LOSS');
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('Encerrada por abandono');

		fixture.componentRef.setInput('outcome', 'DRAW');
		fixture.componentRef.setInput('endReason', 'DRAW_AGREEMENT');
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('Acordo de empate');

		fixture.componentRef.setInput('endReason', null);
		fixture.detectChanges();
		expect(component.reasonLabel()).toBe('Partida encerrada');
	});
});

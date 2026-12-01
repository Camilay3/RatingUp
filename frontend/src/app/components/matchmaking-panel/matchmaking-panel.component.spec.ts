import { TestBed } from '@angular/core/testing';
import { MatchmakingPanelComponent } from './matchmaking-panel.component';

describe('MatchmakingPanelComponent', () => {
	beforeEach(async () => {
		await TestBed.configureTestingModule({
			imports: [MatchmakingPanelComponent],
		}).compileComponents();
	});

	it('renders searching state, formatted timer, connection warning, and cancel action', () => {
		const fixture = TestBed.createComponent(MatchmakingPanelComponent);
		const component = fixture.componentInstance;
		const cancelSpy = jest.spyOn(component.cancel, 'emit');

		fixture.componentRef.setInput('mode', 'SEARCHING');
		fixture.componentRef.setInput('elapsedSeconds', 75);
		fixture.componentRef.setInput('connectionState', 'RECONNECTING');
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.textContent).toContain('Buscando adversário');
		expect(el.querySelector('.timer')?.textContent).toContain('01:15');
		expect(el.querySelector('.conn-warning')?.textContent).toContain('reconectar');

		(el.querySelector('button') as HTMLButtonElement).click();
		expect(cancelSpy).toHaveBeenCalled();
	});

	it('renders matched avatars, opponent name, color, and enterNow action', () => {
		const fixture = TestBed.createComponent(MatchmakingPanelComponent);
		const component = fixture.componentInstance;
		const enterSpy = jest.spyOn(component.enterNow, 'emit');

		fixture.componentRef.setInput('mode', 'MATCHED');
		fixture.componentRef.setInput('myNickname', 'Ada');
		fixture.componentRef.setInput('opponentNickname', 'Kasparov');
		fixture.componentRef.setInput('myColor', 'WHITE');
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.textContent).toContain('Adversário encontrado');
		expect(el.querySelectorAll('.versus-row img.avatar')).toHaveLength(2);
		expect(el.textContent).toContain('Ada');
		expect(el.textContent).toContain('Kasparov');
		expect(el.textContent).toContain('Brancas');

		(el.querySelector('button') as HTMLButtonElement).click();
		expect(enterSpy).toHaveBeenCalled();
	});

	it('renders error and expired states with retry and close actions', () => {
		const fixture = TestBed.createComponent(MatchmakingPanelComponent);
		const component = fixture.componentInstance;
		const retrySpy = jest.spyOn(component.retry, 'emit');
		const closeSpy = jest.spyOn(component.close, 'emit');

		fixture.componentRef.setInput('mode', 'ERROR');
		fixture.componentRef.setInput('errorMessage', 'Servidor indisponível');
		fixture.detectChanges();

		const el: HTMLElement = fixture.nativeElement;
		expect(el.textContent).toContain('Servidor indisponível');
		const buttons = Array.from(el.querySelectorAll('button')) as HTMLButtonElement[];
		buttons[0].click();
		buttons[1].click();

		expect(retrySpy).toHaveBeenCalled();
		expect(closeSpy).toHaveBeenCalled();
	});

	it('computes BLACK/null color labels and handles avatar fallback on error', () => {
		const fixture = TestBed.createComponent(MatchmakingPanelComponent);
		const component = fixture.componentInstance;

		fixture.componentRef.setInput('mode', 'MATCHED');
		fixture.componentRef.setInput('myColor', null);
		fixture.detectChanges();
		expect(component.colorLabel()).toBe('Preparando tabuleiro...');

		fixture.componentRef.setInput('myColor', 'BLACK');
		fixture.detectChanges();
		expect(component.colorLabel()).toBe('Você joga de Pretas');

		const brokenImg = { src: 'http://localhost/broken.png' };
		component.onAvatarError({ target: brokenImg } as unknown as Event);
		expect(brokenImg.src).toBe('/userDefault.webp');

		const defaultImg = { src: 'http://localhost/userDefault.webp' };
		component.onAvatarError({ target: defaultImg } as unknown as Event);
		expect(defaultImg.src).toBe('http://localhost/userDefault.webp');
	});
});

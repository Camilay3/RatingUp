// se o ChessBoard e o Quiz já carregam sem problemas nos seus testes, pode remover estes dois mocks
jest.mock('../chess-board/chess-board', () => ({ ChessBoard: class ChessBoard {} }));
jest.mock('../quiz/quiz', () => ({ Quiz: class Quiz {} }));

import { of, throwError } from 'rxjs';
import { SubtopicoComponent } from './subtopico.component';

const conteudo = {
	chapterId: 2,
	displayOrder: 3,
	title: 'Movimento do cavalo',
	content: '<p>teoria</p>',
	practiceExplanation: null,
};

// o componente usa um subscribe com async: espera as promises pendentes terminarem
const flush = () => new Promise<void>(resolve => setTimeout(resolve, 0));

describe('SubtopicoComponent', () => {
	let router: { navigate: jest.Mock };
	let authService: { atualizarProgresso: jest.Mock };
	let bookService: { getSubtopicContent: jest.Mock; getSubtopicType: jest.Mock };
	let snackBar: { open: jest.Mock };
	let cdr: { detectChanges: jest.Mock };
	let notifier: { clear: jest.Mock; init: jest.Mock; checkNewUnlocks: jest.Mock };
	let component: SubtopicoComponent;

	const criar = () =>
		new SubtopicoComponent(
			router as any,
			authService as any,
			bookService as any,
			snackBar as any,
			cdr as any,
			notifier as any,
		);

	beforeEach(() => {
		window.history.replaceState({ subtopicoId: 7 }, '');

		router = { navigate: jest.fn() };
		authService = { atualizarProgresso: jest.fn().mockReturnValue(of({})) };
		bookService = {
			getSubtopicContent: jest.fn().mockReturnValue(of({ data: conteudo })),
			getSubtopicType: jest.fn().mockReturnValue(of({ type: 'BOARD' })),
		};
		snackBar = { open: jest.fn() };
		cdr = { detectChanges: jest.fn() };
		notifier = {
			clear: jest.fn(),
			init: jest.fn(),
			checkNewUnlocks: jest.fn().mockResolvedValue(0),
		};

		component = criar();
	});

	describe('ngOnInit', () => {
		it('reads the subtopic id from the navigation state', () => {
			expect(component.subtopicId).toBe(7);
		});

		it('loads the content and the practice type', () => {
			component.ngOnInit();

			expect(bookService.getSubtopicContent).toHaveBeenCalledWith(7);
			expect(bookService.getSubtopicType).toHaveBeenCalledWith(7);
			expect(component.subtopicoContent).toEqual(conteudo);
			expect(component.tipoFase).toBe('BOARD');
			expect(cdr.detectChanges).toHaveBeenCalled();
		});

		it('clears the achievements queue and takes a snapshot before the practice', () => {
			component.ngOnInit();

			expect(notifier.clear).toHaveBeenCalledTimes(1);
			expect(notifier.init).toHaveBeenCalledTimes(1);
			expect(notifier.checkNewUnlocks).not.toHaveBeenCalled();
		});

		it('goes home when there is no subtopic id in the state', () => {
			window.history.replaceState({}, '');
			component = criar();

			component.ngOnInit();

			expect(router.navigate).toHaveBeenCalledWith(['']);
		});

		it('shows the server message and goes home when the content fails to load', () => {
			bookService.getSubtopicContent.mockReturnValue(
				throwError(() => ({ error: { message: 'Subtópico bloqueado' } })),
			);

			component.ngOnInit();

			expect(snackBar.open).toHaveBeenCalledWith('Subtópico bloqueado', 'Fechar', { duration: 3000 });
			expect(router.navigate).toHaveBeenCalledWith(['/'], { state: { executarAnimacao: true } });
		});

		it('shows the server message when the practice type fails to load', () => {
			bookService.getSubtopicType.mockReturnValue(
				throwError(() => ({ error: { message: 'Tipo indisponível' } })),
			);

			component.ngOnInit();

			expect(snackBar.open).toHaveBeenCalledWith('Tipo indisponível', 'Fechar', { duration: 3000 });
			expect(component.tipoFase).toBeNull();
		});
	});

	describe('concluirSubtopico', () => {
		beforeEach(() => {
			component.ngOnInit();
			notifier.clear.mockClear();
		});

		it('saves the progress with the chapter and the order of the subtopic', async () => {
			component.concluirSubtopico();
			await flush();

			expect(authService.atualizarProgresso).toHaveBeenCalledWith(2, 3);
		});

		it('goes straight back to the book when no achievement was unlocked', async () => {
			notifier.checkNewUnlocks.mockResolvedValue(0);

			component.concluirSubtopico();
			await flush();

			expect(notifier.checkNewUnlocks).toHaveBeenCalledTimes(1);
			expect(component.mostrarConquistas).toBe(false);
			expect(router.navigate).toHaveBeenCalledWith(['/'], { state: { executarAnimacao: true } });
		});

		it('shows the achievements card instead of navigating when something was unlocked', async () => {
			notifier.checkNewUnlocks.mockResolvedValue(2);

			component.concluirSubtopico();
			await flush();

			expect(component.mostrarConquistas).toBe(true);
			expect(router.navigate).not.toHaveBeenCalled();
			expect(cdr.detectChanges).toHaveBeenCalled();
		});

		it('navigates to the book when the achievements card is closed', () => {
			component.irParaLivro();

			expect(router.navigate).toHaveBeenCalledWith(['/'], { state: { executarAnimacao: true } });
		});

		it('ignores a second click while the first one is being processed', async () => {
			component.concluirSubtopico();
			component.concluirSubtopico();
			await flush();

			expect(authService.atualizarProgresso).toHaveBeenCalledTimes(1);
			expect(notifier.checkNewUnlocks).toHaveBeenCalledTimes(1);
		});

		it('shows the error, does not check achievements and lets the user try again', async () => {
			authService.atualizarProgresso.mockReturnValueOnce(
				throwError(() => ({ error: { message: 'Falha ao salvar' } })),
			);

			component.concluirSubtopico();
			await flush();

			expect(snackBar.open).toHaveBeenCalledWith('Falha ao salvar', 'Fechar', { duration: 3000 });
			expect(component.concluindo).toBe(false);
			expect(notifier.checkNewUnlocks).not.toHaveBeenCalled();
			expect(router.navigate).not.toHaveBeenCalled();

			component.concluirSubtopico();
			await flush();

			expect(authService.atualizarProgresso).toHaveBeenCalledTimes(2);
			expect(router.navigate).toHaveBeenCalledWith(['/'], { state: { executarAnimacao: true } });
		});
	});
});
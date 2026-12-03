import { AuthService } from './../../services/user/auth.service';
import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { BookService } from '../../services/book/book.service';
import { ISubtopicoContent } from '../../interfaces/book/IBook';
import { ChessBoard } from '../chess-board/chess-board';
import { Quiz } from '../quiz/quiz';
import { MatIconModule } from '@angular/material/icon';
import { AchievementNotifierService } from '../../services/achievements/achievements-notifier.service';
import { AchievementsUnlocked } from '../achievements/achievements-unlocked/achievements-unlocked/achievements-unlocked';

@Component({
  selector: 'app-subtopico',
  templateUrl: './subtopico.component.html',
  styleUrls: ['./subtopico.component.scss'],
  imports: [RouterLink, ChessBoard, Quiz, MatIconModule, AchievementsUnlocked]
})
export class SubtopicoComponent implements OnInit {

	subtopicId: number;
	subtopicoContent: ISubtopicoContent | null = null;
	fenDoBackend = 'start';
	tipoFase: 'BOARD' | 'MULTIPLE_CHOICE' | null = null;
	praticaConcluida = false;
	concluindo = false;
	mostrarConquistas = false;

	constructor(
		private readonly router: Router,
		private readonly authService: AuthService,
		private readonly bookService: BookService,
		private readonly snackBar : MatSnackBar,
		private readonly cdr: ChangeDetectorRef,
		private readonly notifier: AchievementNotifierService,
	) {
		this.subtopicId = history.state?.subtopicoId;
	}

	ngOnInit() {
		this.notifier.clear();
		this.notifier.init(); // foto das conquistas antes de concluir

		if(!this.subtopicId) this.router.navigate(['']);

		this.bookService.getSubtopicContent(this.subtopicId).subscribe({
			next: (response) => {
				this.subtopicoContent = response.data;
				this.cdr.detectChanges();
			},
			error: (e) => {
				this.snackBar.open(e.error.message, 'Fechar', { duration: 3000 });
				this.router.navigate(['/'], {
					state: { executarAnimacao: true }
				});
			}
		})

		this.bookService.getSubtopicType(this.subtopicId).subscribe({
			next: (response) => {
				this.tipoFase = response.type;
				this.cdr.detectChanges();
			},
			error: (e) => this.snackBar.open(e.error.message, 'Fechar', { duration: 3000 })
		});
	}

	concluirSubtopico() {
		if (this.concluindo || !this.subtopicoContent) return;
		this.concluindo = true;

		this.authService.atualizarProgresso(this.subtopicoContent.chapterId, this.subtopicoContent.displayOrder).subscribe({
			next: async () => {
				const novas = await this.notifier.checkNewUnlocks();

				if (novas > 0) {
					this.mostrarConquistas = true;
					this.cdr.detectChanges();
				} else {
					this.irParaLivro();
				}
			},
			error: (e) => {
				this.concluindo = false;
				this.snackBar.open(e.error.message, 'Fechar', { duration: 3000 });
			},
		});
	}

	irParaLivro() {
		this.router.navigate(['/'], {
			state: { executarAnimacao: true }
		});
	}
}
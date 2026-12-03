import { AuthService } from '../../services/user/auth.service';
import {
	Component,
	computed,
	input,
	output,
	ViewChild,
	ElementRef,
	HostListener,
	inject,
} from '@angular/core';
import { Router } from '@angular/router';
import { ISheet, ISubtopico, PageData } from '../../interfaces/book/IBook';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatSnackBar } from '@angular/material/snack-bar';
import { environment } from '../../../environments/environment';
import { TransitionService } from '../../services/transition/transition.service';

@Component({
	selector: 'app-page',
	templateUrl: './page.component.html',
	styleUrls: ['./page.component.scss'],
	imports: [MatTooltipModule],
	})
export class PageComponent {
	readonly apiUrl = environment.apiUrl;
	page = input<PageData | null>();
  	side = input<'frente' | 'verso'>();
  	isWaiting = output<boolean>();
  	navigate = output<{ qnt?: number; next?: boolean }>();
  	paginaAtual = input<number>(0);

	@ViewChild('pageRoot', { static: true }) pageRoot!: ElementRef<HTMLElement>;
	private isHovered = false;

	private readonly router = inject(Router);
	private readonly authService = inject(AuthService);
	private readonly snackBar = inject(MatSnackBar);
	private readonly transitionService = inject(TransitionService);

	user = this.authService.getMyUser()?.data;

	onHover(v: boolean) {
		this.isHovered = v;
	}

	private isSubtopicoBlocked(item: PageData | null | undefined): boolean {
		const valid = (item?.type === 'subtópico' && item.isBlocked) ?? false;
		if (valid) this.isWaiting.emit(valid);
		return valid;
	}
	pageIsBlocked = computed(() => this.isSubtopicoBlocked(this.page()));

	asType<T extends PageData['type']>(
		page: PageData | null | undefined,
		type: T
	): Extract<PageData, { type: T }> | undefined {
		return page?.type === type ? (page as Extract<PageData, { type: T }>) : undefined;
	}

	isSubtopico(page: PageData): page is ISubtopico {
		return page.type === 'subtópico';
	}

	setIconList(page: any) {
		if (page.isBlocked) return 'fa-solid fa-lock';
		if (page.lockOpen) return 'fa-solid fa-lock-open';
		return 'fa-solid fa-star';
	}

	async acessarSubtopico(subtopicoId: number, event: MouseEvent): Promise<void> {
		event.stopPropagation();

		const cardEl = (event.currentTarget as HTMLElement).closest('.page') as HTMLElement;
		const imgEl = cardEl?.querySelector<HTMLImageElement>('img.subtopico-img');

		if (!imgEl || !imgEl.complete || imgEl.naturalWidth === 0) {
		this.router.navigate(['/subtopico'], { state: { subtopicoId } });
		return;
		}

		const rect = imgEl.getBoundingClientRect();

		const overlayEvent = new CustomEvent('transition:prepare', {
		detail: { subtopicoId },
		bubbles: true,
		});
		document.dispatchEvent(overlayEvent);

		await this.transitionService.startTransition(imgEl, rect);
	}

	getPages(item: ISheet, outerIndex: number) {
		return [
		{ page: item.front, offset: 1, uid: `${outerIndex}-1` },
		{ page: item.verse, offset: 2, uid: `${outerIndex}-2` },
		];
	}

	multiplasPaginas(qnt: number) {
		this.navigate.emit({ qnt });
	}

	onImageError(event: Event) {
		(event.target as HTMLImageElement).src = '/subtopicos/default.png';
	}

	onCopy(event: ClipboardEvent) {
		const sel = window.getSelection();
		if (!sel || sel.rangeCount === 0) return;
		const selRange = sel.getRangeAt(0);

		const pageRange = document.createRange();
		pageRange.selectNodeContents(this.pageRoot.nativeElement);
		const intersection = document.createRange();

		if (selRange.compareBoundaryPoints(Range.START_TO_START, pageRange) < 0) {
		intersection.setStart(pageRange.startContainer, pageRange.startOffset);
		} else {
		intersection.setStart(selRange.startContainer, selRange.startOffset);
		}

		if (selRange.compareBoundaryPoints(Range.END_TO_END, pageRange) > 0) {
		intersection.setEnd(pageRange.endContainer, pageRange.endOffset);
		} else {
		intersection.setEnd(selRange.endContainer, selRange.endOffset);
		}

		if (intersection.collapsed) return;
		const container = document.createElement('div');
		container.appendChild(intersection.cloneContents());
		container.querySelectorAll('img, picture, svg').forEach((n) => n.remove());

		const html = container.innerHTML;
		const text = container.textContent || '';

		event.preventDefault();
		if (event.clipboardData) {
		event.clipboardData.setData('text/plain', text);
		event.clipboardData.setData('text/html', html);
		} else if ((window as any).clipboardData) {
		(window as any).clipboardData.setData('Text', text);
		}
	}

	@HostListener('document:keydown', ['$event'])
	handleKeydown(e: KeyboardEvent) {
		if (!((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'a')) return;
		if (!this.pageRoot) return;

		const active = document.activeElement;
		let shouldSelect = false;

		if (active && this.pageRoot.nativeElement.contains(active)) shouldSelect = true;
		if (this.isHovered) shouldSelect = true;

		try {
		const sel = window.getSelection();
		if (sel && sel.rangeCount > 0) {
			const r = sel.getRangeAt(0);
			if (r && !r.collapsed) {
			if (r.intersectsNode && r.intersectsNode(this.pageRoot.nativeElement))
				shouldSelect = true;
			}
		}
		} catch {}

		if (!shouldSelect) return;

		e.preventDefault();
		const sel = window.getSelection();
		if (!sel) return;
		sel.removeAllRanges();
		const range = document.createRange();
		range.selectNodeContents(this.pageRoot.nativeElement);
		sel.addRange(range);
	}

	logout() {
		this.authService.logout().subscribe({
		next: () => this.router.navigateByUrl('/acesso'),
		error: (e) => this.snackBar.open(e.error.message, 'Fechar', { duration: 3000 }),
		});
	}

	verPerfil() {
		this.router.navigateByUrl('/perfil');
	}

	jogar() {
		this.router.navigateByUrl('/jogar');
	}

	acessarAdmin() {
		this.router.navigateByUrl('/admin');
	}

	get isAdmin(): boolean {
		return this.authService.getMyUser()?.data?.role?.toUpperCase() === 'ADMIN';
	}

	get avatarSrc(): string {
		return this.user?.avatarUrl
			? `${environment.apiUrl}${this.user.avatarUrl}`
			: '/userDefault.webp';
	}
}

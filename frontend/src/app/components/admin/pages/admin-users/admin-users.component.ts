import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { environment } from '../../../../../environments/environment';
import {
	IAdminUser,
	IAdminUserUpdatePayload,
	UserRole,
	UserStatusFilter,
} from '../../../../interfaces/admin/IAdminUser';
import { AdminUserService } from '../../../../services/admin/admin-user.service';
import { AuthService } from '../../../../services/user/auth.service';
import { AdminConfirmDialogComponent } from '../../shared/admin-confirm-dialog/admin-confirm-dialog.component';
import { AdminUserModalComponent } from './user-modal/admin-user-modal.component';

interface ConfirmActionState {
	title: string;
	message: string;
	confirmLabel: string;
	variant: 'danger' | 'warning' | 'primary';
	run: () => void;
}

@Component({
	selector: 'app-admin-users',
	imports: [FormsModule, AdminUserModalComponent, AdminConfirmDialogComponent],
	templateUrl: './admin-users.component.html',
	styleUrls: ['./admin-users.component.scss'],
})
export class AdminUsersComponent implements OnInit {
	private readonly adminUserService = inject(AdminUserService);
	private readonly authService = inject(AuthService);
	private readonly snackBar = inject(MatSnackBar);

	readonly users = signal<IAdminUser[]>([]);
	readonly isLoading = signal(true);
	readonly loadError = signal<string | null>(null);
	readonly isActionBusy = signal(false);

	readonly searchTerm = signal('');
	readonly roleFilter = signal<'ALL' | UserRole>('ALL');
	readonly statusFilter = signal<UserStatusFilter>('ALL');

	readonly currentPage = signal(1);
	readonly pageSize = signal(8);

	readonly selectedUser = signal<IAdminUser | null>(null);
	readonly modalMode = signal<'details' | 'edit' | null>(null);
	readonly pendingConfirm = signal<ConfirmActionState | null>(null);

	readonly summary = computed(() => {
		const list = this.users();
		return {
			total: list.length,
			active: list.filter((u) => u.active && !u.blocked).length,
			blocked: list.filter((u) => u.active && u.blocked).length,
			inactive: list.filter((u) => !u.active).length,
		};
	});

	readonly filteredUsers = computed(() => {
		const term = this.searchTerm().trim().toLowerCase();
		const role = this.roleFilter();
		const status = this.statusFilter();

		return this.users().filter((user) => {
			if (role !== 'ALL' && user.role !== role) {
				return false;
			}
			if (status === 'ACTIVE' && (!user.active || user.blocked)) {
				return false;
			}
			if (status === 'BLOCKED' && (!user.active || !user.blocked)) {
				return false;
			}
			if (status === 'INACTIVE' && user.active) {
				return false;
			}
			if (!term) {
				return true;
			}
			return (
				user.name.toLowerCase().includes(term) ||
				user.nickname.toLowerCase().includes(term) ||
				user.email.toLowerCase().includes(term)
			);
		});
	});

	readonly totalPages = computed(() =>
		Math.max(1, Math.ceil(this.filteredUsers().length / this.pageSize()))
	);

	readonly paginatedUsers = computed(() => {
		const list = this.filteredUsers();
		const size = this.pageSize();
		const safePage = Math.min(Math.max(1, this.currentPage()), this.totalPages());
		const start = (safePage - 1) * size;
		return list.slice(start, start + size);
	});

	readonly hasActiveFilters = computed(
		() =>
			this.searchTerm().trim() !== '' ||
			this.roleFilter() !== 'ALL' ||
			this.statusFilter() !== 'ALL'
	);

	readonly rangeLabel = computed(() => {
		const total = this.filteredUsers().length;
		if (total === 0) return '0 de 0';
		const size = this.pageSize();
		const safePage = Math.min(Math.max(1, this.currentPage()), this.totalPages());
		const start = (safePage - 1) * size + 1;
		const end = Math.min(safePage * size, total);
		return `Mostrando ${start}–${end} de ${total}`;
	});

	ngOnInit(): void {
		this.loadUsers();
	}

	loadUsers(): void {
		this.isLoading.set(true);
		this.loadError.set(null);

		this.adminUserService.listUsers().subscribe({
			next: (res) => {
				this.users.set(res.data ?? []);
				this.isLoading.set(false);
			},
			error: (err: HttpErrorResponse) => {
				const msg = this.extractErrorMessage(err, 'Não foi possível carregar os usuários.');
				this.loadError.set(msg);
				this.isLoading.set(false);
				this.showError(msg);
			},
		});
	}

	onSearchChange(value: string): void {
		this.searchTerm.set(value);
		this.currentPage.set(1);
	}

	onRoleFilterChange(value: 'ALL' | UserRole): void {
		this.roleFilter.set(value);
		this.currentPage.set(1);
	}

	onStatusFilterChange(value: UserStatusFilter): void {
		this.statusFilter.set(value);
		this.currentPage.set(1);
	}

	onPageSizeChange(value: number | string): void {
		this.pageSize.set(Number(value));
		this.currentPage.set(1);
	}

	clearFilters(): void {
		this.searchTerm.set('');
		this.roleFilter.set('ALL');
		this.statusFilter.set('ALL');
		this.currentPage.set(1);
	}

	prevPage(): void {
		this.currentPage.update((page) => Math.max(1, page - 1));
	}

	nextPage(): void {
		this.currentPage.update((page) => Math.min(this.totalPages(), page + 1));
	}

	isSelf(user: IAdminUser): boolean {
		return this.authService.getMyUser()?.data?.id === user.id;
	}

	avatarSrc(user: IAdminUser): string {
		return user.avatarUrl ? `${environment.apiUrl}${user.avatarUrl}` : '/userDefault.webp';
	}

	getStatusKey(user: IAdminUser): 'active' | 'blocked' | 'inactive' {
		if (!user.active) return 'inactive';
		if (user.blocked) return 'blocked';
		return 'active';
	}

	getStatusLabel(user: IAdminUser): string {
		if (!user.active) return 'Desativado';
		if (user.blocked) return 'Bloqueado';
		return 'Ativo';
	}

	openDetails(user: IAdminUser): void {
		this.selectedUser.set(user);
		this.modalMode.set('details');

		this.adminUserService.getUserById(user.id).subscribe({
			next: (res) => {
				if (res.data && this.selectedUser()?.id === user.id) {
					this.selectedUser.set(res.data);
					this.replaceUserInList(res.data);
				}
			},
			error: (err: HttpErrorResponse) => {
				this.showError(this.extractErrorMessage(err, 'Erro ao atualizar detalhes do usuário.'));
			},
		});
	}

	openEdit(user: IAdminUser): void {
		this.selectedUser.set(user);
		this.modalMode.set('edit');
	}

	switchToEdit(): void {
		this.modalMode.set('edit');
	}

	closeModal(): void {
		if (!this.isActionBusy()) {
			this.selectedUser.set(null);
			this.modalMode.set(null);
		}
	}

	handleSaveUser(payload: IAdminUserUpdatePayload): void {
		const target = this.selectedUser();
		if (!target || this.isActionBusy()) return;

		this.isActionBusy.set(true);
		this.adminUserService.updateUser(target.id, payload).subscribe({
			next: (res) => {
				this.replaceUserInList(res.data);
				this.isActionBusy.set(false);
				this.selectedUser.set(null);
				this.modalMode.set(null);
				this.showSuccess(res.message || 'Usuário atualizado com sucesso!');
			},
			error: (err: HttpErrorResponse) => {
				this.isActionBusy.set(false);
				this.showError(this.extractErrorMessage(err, 'Erro ao atualizar dados do usuário.'));
			},
		});
	}

	confirmToggleRole(user: IAdminUser): void {
		if (this.isSelf(user) || !user.active) return;

		const nextRole: UserRole = user.role === 'ADMIN' ? 'USER' : 'ADMIN';
		this.pendingConfirm.set({
			title: 'Alterar permissão do usuário',
			message: `Deseja alterar a permissão de ${user.nickname} de ${user.role} para ${nextRole}?`,
			confirmLabel: `Alterar para ${nextRole}`,
			variant: 'warning',
			run: () => this.executeRoleUpdate(user.id, nextRole),
		});
	}

	confirmToggleBlock(user: IAdminUser): void {
		if (this.isSelf(user) || !user.active) return;

		const shouldBlock = !user.blocked;
		this.pendingConfirm.set({
			title: shouldBlock ? 'Bloquear conta' : 'Desbloquear conta',
			message: shouldBlock
				? `Bloquear ${user.nickname} impedirá o acesso imediato da conta à plataforma. Deseja continuar?`
				: `Deseja desbloquear a conta de ${user.nickname} para restaurar seu acesso?`,
			confirmLabel: shouldBlock ? 'Bloquear usuário' : 'Desbloquear usuário',
			variant: shouldBlock ? 'warning' : 'primary',
			run: () => this.executeBlockUpdate(user.id, shouldBlock),
		});
	}

	confirmToggleActive(user: IAdminUser): void {
		if (this.isSelf(user)) return;

		if (user.active) {
			this.pendingConfirm.set({
				title: 'Desativar / excluir conta',
				message: `Esta ação desativará a conta de ${user.nickname} (soft delete), preservando seu histórico e impedindo login. Deseja confirmar?`,
				confirmLabel: 'Desativar conta',
				variant: 'danger',
				run: () => this.executeDeactivate(user.id),
			});
		} else {
			this.pendingConfirm.set({
				title: 'Reativar conta',
				message: `Deseja reativar a conta de ${user.nickname}?`,
				confirmLabel: 'Reativar conta',
				variant: 'primary',
				run: () => this.executeReactivate(user.id),
			});
		}
	}

	executePendingConfirm(): void {
		const action = this.pendingConfirm();
		if (!action || this.isActionBusy()) return;
		action.run();
	}

	cancelPendingConfirm(): void {
		if (!this.isActionBusy()) {
			this.pendingConfirm.set(null);
		}
	}

	private executeRoleUpdate(id: number, role: UserRole): void {
		this.isActionBusy.set(true);
		this.adminUserService.updateUserRole(id, role).subscribe({
			next: (res) => this.finishConfirmedAction(res.data, res.message || 'Permissão atualizada.'),
			error: (err: HttpErrorResponse) =>
				this.failConfirmedAction(err, 'Não foi possível alterar a permissão.'),
		});
	}

	private executeBlockUpdate(id: number, blocked: boolean): void {
		this.isActionBusy.set(true);
		this.adminUserService.updateUserBlockStatus(id, blocked).subscribe({
			next: (res) =>
				this.finishConfirmedAction(
					res.data,
					res.message || (blocked ? 'Usuário bloqueado.' : 'Usuário desbloqueado.')
				),
			error: (err: HttpErrorResponse) =>
				this.failConfirmedAction(err, 'Não foi possível atualizar o status de bloqueio.'),
		});
	}

	private executeDeactivate(id: number): void {
		this.isActionBusy.set(true);
		this.adminUserService.deactivateUser(id).subscribe({
			next: (res) => this.finishConfirmedAction(res.data, res.message || 'Usuário desativado.'),
			error: (err: HttpErrorResponse) =>
				this.failConfirmedAction(err, 'Não foi possível desativar o usuário.'),
		});
	}

	private executeReactivate(id: number): void {
		this.isActionBusy.set(true);
		this.adminUserService.reactivateUser(id).subscribe({
			next: (res) => this.finishConfirmedAction(res.data, res.message || 'Usuário reativado.'),
			error: (err: HttpErrorResponse) =>
				this.failConfirmedAction(err, 'Não foi possível reativar o usuário.'),
		});
	}

	private finishConfirmedAction(updatedUser: IAdminUser, message: string): void {
		this.replaceUserInList(updatedUser);
		this.isActionBusy.set(false);
		this.pendingConfirm.set(null);
		this.showSuccess(message);
	}

	private failConfirmedAction(err: HttpErrorResponse, fallback: string): void {
		this.isActionBusy.set(false);
		this.pendingConfirm.set(null);
		this.showError(this.extractErrorMessage(err, fallback));
	}

	private replaceUserInList(updated: IAdminUser): void {
		this.users.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
	}

	private extractErrorMessage(err: HttpErrorResponse, fallback: string): string {
		const body = err?.error as { message?: string } | undefined;
		return body?.message || fallback;
	}

	private showSuccess(message: string): void {
		this.snackBar.open(message, 'Fechar', {
			duration: 3000,
			panelClass: ['snack-success'],
		});
	}

	private showError(message: string): void {
		this.snackBar.open(message, 'Fechar', { duration: 4000 });
	}
}

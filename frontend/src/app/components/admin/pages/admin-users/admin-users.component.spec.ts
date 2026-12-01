import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { of, throwError } from 'rxjs';
import { IAdminUser } from '../../../../interfaces/admin/IAdminUser';
import { IMyUser } from '../../../../interfaces/user/IMyUser';
import { AdminUserService } from '../../../../services/admin/admin-user.service';
import { AuthService } from '../../../../services/user/auth.service';
import { AdminUsersComponent } from './admin-users.component';

describe('AdminUsersComponent', () => {
	let adminUserService: Record<string, jest.Mock>;
	let snackBar: { open: jest.Mock };
	let component: AdminUsersComponent;

	const mockUsers: IAdminUser[] = [
		{
			id: 1,
			name: 'Administrador Master',
			nickname: 'MasterAdmin',
			email: 'admin@ratingup.com',
			telefone: '85999998888',
			role: 'ADMIN',
			creationDate: '2026-01-01T10:00:00',
			avatarUrl: null,
			experience: 500,
			active: true,
			blocked: false,
			deletedAt: null,
		},
		{
			id: 2,
			name: 'Ana Jogadora Silva',
			nickname: 'anachess',
			email: 'ana@ratingup.com',
			telefone: '85988887777',
			role: 'USER',
			creationDate: '2026-02-01T10:00:00',
			avatarUrl: null,
			experience: 120,
			active: true,
			blocked: false,
			deletedAt: null,
		},
		{
			id: 3,
			name: 'Bruno Bloqueado Souza',
			nickname: 'brunochess',
			email: 'bruno@ratingup.com',
			telefone: '85977776666',
			role: 'USER',
			creationDate: '2026-03-01T10:00:00',
			avatarUrl: null,
			experience: 30,
			active: true,
			blocked: true,
			deletedAt: null,
		},
		{
			id: 4,
			name: 'Carla Desativada Lima',
			nickname: 'carlachess',
			email: 'carla@ratingup.com',
			telefone: '85966665555',
			role: 'USER',
			creationDate: '2026-04-01T10:00:00',
			avatarUrl: null,
			experience: 0,
			active: false,
			blocked: false,
			deletedAt: '2026-05-01T10:00:00',
		},
	];

	beforeEach(() => {
		adminUserService = {
			listUsers: jest.fn().mockReturnValue(of({ status: true, message: 'ok', data: mockUsers })),
			getUserById: jest
				.fn()
				.mockImplementation((id: number) =>
					of({ status: true, message: 'ok', data: mockUsers.find((u) => u.id === id) })
				),
			updateUser: jest.fn().mockImplementation((id: number, payload: any) =>
				of({
					status: true,
					message: 'Usuário atualizado com sucesso',
					data: { ...mockUsers[1], ...payload, id },
				})
			),
			deactivateUser: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Usuário desativado',
					data: { ...mockUsers[1], active: false, deletedAt: '2026-06-01T10:00:00' },
				})
			),
			reactivateUser: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Usuário reativado',
					data: { ...mockUsers[3], active: true, deletedAt: null },
				})
			),
			updateUserRole: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Permissão atualizada',
					data: { ...mockUsers[1], role: 'ADMIN' },
				})
			),
			updateUserBlockStatus: jest.fn().mockReturnValue(
				of({
					status: true,
					message: 'Usuário bloqueado',
					data: { ...mockUsers[1], blocked: true },
				})
			),
		};

		snackBar = { open: jest.fn() };
		const authUserSignal = signal<IMyUser | null>({
			status: true,
			message: 'ok',
			data: {
				id: 1,
				name: 'Administrador Master',
				nickname: 'MasterAdmin',
				email: 'admin@ratingup.com',
				telefone: '85999998888',
				role: 'ADMIN',
				creationDate: '2026-01-01',
				avatarUrl: null,
			},
		});

		TestBed.configureTestingModule({
			imports: [AdminUsersComponent],
			providers: [
				{ provide: AdminUserService, useValue: adminUserService },
				{ provide: AuthService, useValue: { getMyUser: authUserSignal.asReadonly() } },
				{ provide: MatSnackBar, useValue: snackBar },
			],
		});

		const fixture = TestBed.createComponent(AdminUsersComponent);
		component = fixture.componentInstance;
		fixture.detectChanges();
	});

	it('loads users and computes summary metrics', () => {
		expect(component.users()).toHaveLength(4);
		expect(component.isLoading()).toBe(false);
		expect(component.summary()).toEqual({ total: 4, active: 2, blocked: 1, inactive: 1 });
	});

	it('sets error state when loading fails', () => {
		adminUserService['listUsers'].mockReturnValueOnce(
			throwError(() => ({ error: { message: 'Falha de rede' } }))
		);

		component.loadUsers();

		expect(component.loadError()).toBe('Falha de rede');
		expect(component.isLoading()).toBe(false);
		expect(snackBar.open).toHaveBeenCalled();
	});

	it('filters by search term, role, and status', () => {
		component.onSearchChange('ana@ratingup');
		expect(component.filteredUsers().map((u) => u.id)).toEqual([2]);

		component.clearFilters();
		component.onRoleFilterChange('ADMIN');
		expect(component.filteredUsers().map((u) => u.id)).toEqual([1]);

		component.onRoleFilterChange('ALL');
		component.onStatusFilterChange('BLOCKED');
		expect(component.filteredUsers().map((u) => u.id)).toEqual([3]);

		component.onStatusFilterChange('INACTIVE');
		expect(component.filteredUsers().map((u) => u.id)).toEqual([4]);
	});

	it('paginates filtered results', () => {
		component.onPageSizeChange(2);
		expect(component.totalPages()).toBe(2);
		expect(component.paginatedUsers().map((u) => u.id)).toEqual([1, 2]);

		component.nextPage();
		expect(component.currentPage()).toBe(2);
		expect(component.paginatedUsers().map((u) => u.id)).toEqual([3, 4]);

		component.prevPage();
		expect(component.currentPage()).toBe(1);
	});

	it('opens details modal and refreshes user from API', () => {
		component.openDetails(mockUsers[1]);

		expect(component.modalMode()).toBe('details');
		expect(component.selectedUser()?.id).toBe(2);
		expect(adminUserService['getUserById']).toHaveBeenCalledWith(2);
	});

	it('saves user updates from edit modal', () => {
		component.openEdit(mockUsers[1]);
		component.handleSaveUser({
			name: 'Ana Jogadora Atualizada',
			nickname: 'anachess2',
			email: 'ana2@ratingup.com',
			telefone: '85988880000',
		});

		expect(adminUserService['updateUser']).toHaveBeenCalledWith(2, expect.objectContaining({
			email: 'ana2@ratingup.com',
		}));
		expect(component.modalMode()).toBeNull();
		expect(component.users().find((u) => u.id === 2)?.email).toBe('ana2@ratingup.com');
		expect(snackBar.open).toHaveBeenCalledWith(
			'Usuário atualizado com sucesso',
			'Fechar',
			expect.objectContaining({ panelClass: ['snack-success'] })
		);
	});

	it('requires confirmation before changing role, blocking, deactivating, or reactivating', () => {
		component.confirmToggleRole(mockUsers[1]);
		expect(adminUserService['updateUserRole']).not.toHaveBeenCalled();
		component.cancelPendingConfirm();
		expect(component.pendingConfirm()).toBeNull();

		component.confirmToggleRole(mockUsers[1]);
		component.executePendingConfirm();
		expect(adminUserService['updateUserRole']).toHaveBeenCalledWith(2, 'ADMIN');

		component.confirmToggleBlock(mockUsers[1]);
		component.executePendingConfirm();
		expect(adminUserService['updateUserBlockStatus']).toHaveBeenCalledWith(2, true);

		component.confirmToggleActive(mockUsers[1]);
		component.executePendingConfirm();
		expect(adminUserService['deactivateUser']).toHaveBeenCalledWith(2);

		component.confirmToggleActive(mockUsers[3]);
		component.executePendingConfirm();
		expect(adminUserService['reactivateUser']).toHaveBeenCalledWith(4);
	});

	it('prevents destructive actions on the logged-in admin account', () => {
		component.confirmToggleRole(mockUsers[0]);
		component.confirmToggleBlock(mockUsers[0]);
		component.confirmToggleActive(mockUsers[0]);

		expect(component.pendingConfirm()).toBeNull();
	});
});

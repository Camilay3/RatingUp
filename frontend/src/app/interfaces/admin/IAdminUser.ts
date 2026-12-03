export type UserRole = 'USER' | 'ADMIN';
export type UserStatusFilter = 'ALL' | 'ACTIVE' | 'BLOCKED' | 'INACTIVE';

export interface IAdminUser {
	id: number;
	name: string;
	nickname: string;
	email: string;
	telefone: string;
	role: UserRole;
	creationDate: string | null;
	avatarUrl: string | null;
	experience: number;
	active: boolean;
	blocked: boolean;
	deletedAt: string | null;
}

export interface IAdminUserUpdatePayload {
	name: string;
	nickname: string;
	email: string;
	telefone: string;
}

export interface IAdminApiResponse<T> {
	status: boolean;
	message: string;
	data: T;
}

import { IResponse } from "../IResponse"

export interface IMyUser extends IResponse {
	data: {
		id: number
		name: string
		nickname: string
		email: string
		telefone: string
		role: string
		creationDate: string
		avatarUrl: string | null
		activeTitle?: string | null
	}
}

export interface IProgresso extends IResponse {
	data: {
		chapter: number
		subtopic: number
	}
}
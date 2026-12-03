export interface IAdminChapter {
	id: number;
	title: string;
	description: string | null;
	displayOrder: number;
	subtopicsCount: number;
}

export interface IAdminChapterCreatePayload {
	title: string;
	description?: string;
	displayOrder?: number | null;
}

export interface IAdminChapterUpdatePayload {
	title?: string;
	description?: string;
	displayOrder?: number | null;
}

export interface IAdminChapterReorderPayload {
	chapterIds: number[];
}

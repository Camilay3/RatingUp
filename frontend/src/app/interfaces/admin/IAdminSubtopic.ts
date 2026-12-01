export type SubtopicType = 'BOARD' | 'MULTIPLE_CHOICE';

export interface IAdminSubtopic {
	id: number;
	chapterId: number;
	chapterTitle: string | null;
	title: string;
	type: SubtopicType;
	displayOrder: number;
	content: string | null;
	practiceExplanation: string | null;
}

export interface IAdminSubtopicCreatePayload {
	chapterId: number;
	title: string;
	type: SubtopicType;
	displayOrder?: number | null;
}

export interface IAdminSubtopicUpdatePayload {
	title?: string;
	type?: SubtopicType;
	displayOrder?: number | null;
	chapterId?: number;
}

export interface IAdminSubtopicReorderPayload {
	chapterId: number;
	subtopicIds: number[];
}

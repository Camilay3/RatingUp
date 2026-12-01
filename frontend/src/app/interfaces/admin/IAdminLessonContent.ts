import { SubtopicType } from './IAdminSubtopic';

export interface IAdminBoardContent {
	subtopicId: number;
	initialFen: string;
	solutionMoves: string;
	opponentMoves: string | null;
	practiceExplanation: string | null;
}

export interface IAdminBoardContentPayload {
	initialFen: string;
	solutionMoves: string;
	opponentMoves?: string | null;
	practiceExplanation?: string | null;
}

export interface IAdminQuizOption {
	id: number;
	questionId: number;
	optionText: string;
	isCorrect: boolean;
}

export interface IAdminOptionCreatePayload {
	optionText: string;
	isCorrect: boolean;
}

export interface IAdminOptionUpdatePayload {
	optionText?: string;
	isCorrect?: boolean;
}

export interface IAdminQuizQuestion {
	id: number;
	subtopicId: number;
	questionText: string;
	options: IAdminQuizOption[];
}

export interface IAdminQuestionCreatePayload {
	questionText: string;
	options?: IAdminOptionCreatePayload[];
}

export interface IAdminLessonOverview {
	subtopicId: number;
	title: string;
	type: SubtopicType;
	content: string | null;
	board: IAdminBoardContent | null;
	question: IAdminQuizQuestion | null;
}

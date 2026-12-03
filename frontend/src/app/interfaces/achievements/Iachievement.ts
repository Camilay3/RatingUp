export type AchievementCategory = 'THEORETICAL' | 'TACTICAL' | 'CONSISTENCY';
export type AchievementType = 'ONE_SHOT' | 'INCREMENTAL' | 'MILESTONE';

/** AchievementResponseDTO: GET /achievement */
export interface Achievement {
  id: number;
  code: string;
  title: string;
  description: string;
  category: AchievementCategory;
  type?: AchievementType;
  targetValue: number;
  rewardExperience: number;
  rewardTitle: string | null;
}

/** UserAchievementResponseDTO: GET /achievement/me e /achievement/users/{id} */
export interface UserAchievement {
  achievementId: number;
  code: string;
  title: string;
  description: string;
  category?: AchievementCategory;
  type?: AchievementType;
  currentProgress: number;
  targetValue: number;
  progressPercentage?: number;
  isCompleted: boolean;
  completedAt: string | null;
  rewardExperience?: number;
  rewardTitle?: string | null;
}

/** Junção das duas listas, usada pelo template */
export interface AchievementView extends Achievement {
  completed: boolean;
  inProgress: boolean;
  currentProgress: number;
  completedAt: string | null;
  percent: number;
}
// troque por um union com os valores reais do enum AchievementCategory
export type AchievementCategory = string;

/** AchievementResponseDTO: GET /achievement */
export interface Achievement {
  id: number;
  code: string;
  title: string;
  description: string;
  category: AchievementCategory;
  targetValue: number;
  rewardExperience: number;
  rewardTitle: string | null;
}

/** UserAchievementResponseDTO: GET /achievement/me e /achievement/users/{id} */
export interface UserAchievement {
  achievementId: number;
  code: string;
  title: string;          // ver observação sobre o "Title" abaixo
  description: string;
  currentProgress: number;
  targetValue: number;
  isCompleted: boolean;
  completedAt: string | null;
}

/** Junção das duas listas, usada pelo template */
export interface AchievementView extends Achievement {
  completed: boolean;
  currentProgress: number;
  completedAt: string | null;
  percent: number;
}
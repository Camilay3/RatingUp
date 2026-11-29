export interface Achievement {
  id: number;
  name: string;
  description: string;
  iconUrl?: string;
}

/** Resposta de GET /achievement/me e /achievement/users/{userId} (UserAchievementResponseDTO) */
export interface UserAchievement {
  id: number;
  achievement: Achievement;
  isCompleted: boolean;
  progress?: number;
  unlockedAt?: string;
}

/** Junção das duas listas, usada pelo template do componente */
export interface AchievementView extends Achievement {
  completed: boolean;
  progress?: number;
  unlockedAt?: string;
}
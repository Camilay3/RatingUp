ALTER TABLE achievements
    ADD COLUMN type VARCHAR(20) NOT NULL DEFAULT 'ONE_SHOT';

ALTER TABLE achievements
    ADD CONSTRAINT chk_achievements_type CHECK (type IN ('ONE_SHOT', 'INCREMENTAL', 'MILESTONE')),
    ADD CONSTRAINT chk_achievements_category CHECK (category IN ('THEORETICAL', 'TACTICAL', 'CONSISTENCY')),
    ADD CONSTRAINT chk_achievements_target_positive CHECK (target_value > 0),
    ADD CONSTRAINT chk_achievements_reward_xp_non_negative CHECK (reward_experience >= 0);

ALTER TABLE user_achievements
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE user_achievements
    ADD CONSTRAINT chk_user_achievements_progress_non_negative CHECK (current_progress >= 0);

CREATE INDEX idx_user_achievements_user_id ON user_achievements (user_id);
CREATE INDEX idx_user_achievements_user_completed ON user_achievements (user_id, is_completed);

UPDATE achievements
SET type = 'INCREMENTAL'
WHERE code = 'COMPLETE_10_LESSONS';

UPDATE achievements
SET type = 'ONE_SHOT'
WHERE code IN ('FIRST_MATCH', 'FIRST_MULTIPLAYER_VICTORY', 'TACTICAL_FORK');

INSERT INTO achievements (code, title, description, category, type, target_value, reward_experience, reward_title)
VALUES
    ('FIRST_LOGIN', 'Primeiro Login', 'Realize seu primeiro acesso à plataforma RatingUp', 'CONSISTENCY', 'ONE_SHOT', 1, 25, NULL),
    ('FIRST_LESSON', 'Primeira Lição', 'Conclua sua primeira lição no livro interativo', 'THEORETICAL', 'ONE_SHOT', 1, 50, NULL),
    ('FIRST_CHAPTER_COMPLETED', 'Capítulo Concluído', 'Conclua todos os subtópicos de um capítulo do livro', 'THEORETICAL', 'ONE_SHOT', 1, 150, 'Estudioso'),
    ('ANSWER_5_QUIZZES', 'Mente Afiada', 'Acerte 5 quizzes teóricos de múltipla escolha', 'THEORETICAL', 'INCREMENTAL', 5, 150, NULL),
    ('SOLVE_5_BOARD_PRACTICES', 'Prática no Tabuleiro', 'Conclua 5 exercícios práticos no tabuleiro', 'TACTICAL', 'INCREMENTAL', 5, 150, 'Praticante'),
    ('FIRST_CHECKMATE', 'Xeque-Mate!', 'Vença uma partida multiplayer aplicando xeque-mate', 'TACTICAL', 'ONE_SHOT', 1, 150, 'Finalizador'),
    ('PLAY_10_MATCHES', 'Jogador Dedicado', 'Complete 10 partidas no modo multiplayer', 'CONSISTENCY', 'INCREMENTAL', 10, 200, 'Veterano'),
    ('WIN_5_MATCHES', 'Em Boa Fase', 'Conquiste 5 vitórias em partidas multiplayer', 'CONSISTENCY', 'INCREMENTAL', 5, 250, 'Competidor'),
    ('REACH_RATING_600', 'Rumo ao Topo', 'Alcance 600 pontos de rating Elo em qualquer categoria', 'CONSISTENCY', 'MILESTONE', 600, 300, 'Estrategista')
ON CONFLICT (code) DO NOTHING;

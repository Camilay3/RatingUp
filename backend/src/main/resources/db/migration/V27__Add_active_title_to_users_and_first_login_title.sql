ALTER TABLE users
    ADD COLUMN active_title VARCHAR(50) NOT NULL DEFAULT 'Iniciante';

UPDATE achievements
SET reward_title = 'Iniciante'
WHERE code = 'FIRST_LOGIN';

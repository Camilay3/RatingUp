ALTER TABLE games
    ADD COLUMN started_at            TIMESTAMP,
    ADD COLUMN white_disconnected_at TIMESTAMP,
    ADD COLUMN black_disconnected_at TIMESTAMP;

CREATE TABLE game_moves
(
    id                BIGSERIAL    PRIMARY KEY,
    game_id           BIGINT       NOT NULL REFERENCES games (id) ON DELETE CASCADE,
    player_id         BIGINT       NOT NULL REFERENCES users (id),
    move_number       INTEGER      NOT NULL,
    side              VARCHAR(10)  NOT NULL,
    from_square       VARCHAR(2)   NOT NULL,
    to_square         VARCHAR(2)   NOT NULL,
    promotion         VARCHAR(2),
    uci               VARCHAR(10)  NOT NULL,
    fen_after         VARCHAR(100) NOT NULL,
    time_spent_ms     BIGINT       NOT NULL DEFAULT 0,
    remaining_time_ms BIGINT       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_game_move_number UNIQUE (game_id, move_number)
);

CREATE INDEX idx_game_moves_game_id ON game_moves (game_id, move_number);

CREATE TABLE matchmaking_queue
(
    id                    BIGSERIAL   PRIMARY KEY,
    user_id               BIGINT      NOT NULL REFERENCES users (id),
    initial_time_seconds  INTEGER     NOT NULL,
    increment_seconds     INTEGER     NOT NULL,
    time_control_category VARCHAR(20) NOT NULL,
    rating                INTEGER     NOT NULL,
    status                VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    matched_game_id       BIGINT      REFERENCES games (id),
    joined_at             TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uk_matchmaking_queue_active_user
    ON matchmaking_queue (user_id)
    WHERE status = 'WAITING';

CREATE INDEX idx_matchmaking_queue_waiting_tc
    ON matchmaking_queue (status, initial_time_seconds, increment_seconds, joined_at);

DROP TABLE IF EXISTS messages CASCADE;
DROP TABLE IF EXISTS user_chatrooms CASCADE;
DROP TABLE IF EXISTS chatrooms CASCADE;
DROP TABLE IF EXISTS users CASCADE;

CREATE TABLE users (
    id       BIGSERIAL PRIMARY KEY,
    login    VARCHAR(80) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL
);

CREATE TABLE chatrooms (
    id       BIGSERIAL PRIMARY KEY,
    name     VARCHAR(120) NOT NULL UNIQUE,
    owner_id BIGINT NOT NULL REFERENCES users(id)
);

CREATE TABLE user_chatrooms (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    room_id BIGINT NOT NULL REFERENCES chatrooms(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, room_id)
);

CREATE TABLE messages (
    id         BIGSERIAL PRIMARY KEY,
    author_id  BIGINT REFERENCES users(id),
    room_id    BIGINT REFERENCES chatrooms(id),
    text       TEXT,
    message_time TIMESTAMP
);

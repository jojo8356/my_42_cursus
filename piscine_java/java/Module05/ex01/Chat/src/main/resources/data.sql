INSERT INTO users (login, password) VALUES
  ('alice', 'alice-secret'),
  ('bob', 'bob-secret'),
  ('carol', 'carol-secret'),
  ('dave', 'dave-secret'),
  ('erin', 'erin-secret');

INSERT INTO chatrooms (name, owner_id) VALUES
  ('general', 1),
  ('java', 2),
  ('database', 3),
  ('testing', 4),
  ('random', 5);

INSERT INTO user_chatrooms (user_id, room_id) VALUES
  (1, 1), (2, 1), (2, 2), (3, 3), (4, 4), (5, 5);

INSERT INTO messages (author_id, room_id, text, message_time) VALUES
  (1, 1, 'Welcome to the chat', TIMESTAMP '2026-01-01 09:00:00'),
  (2, 1, 'Hello Alice', TIMESTAMP '2026-01-01 09:01:00'),
  (2, 2, 'Java is ready', TIMESTAMP '2026-01-01 09:02:00'),
  (3, 3, 'Database setup complete', TIMESTAMP '2026-01-01 09:03:00'),
  (4, 4, 'Tests are green', TIMESTAMP '2026-01-01 09:04:00');

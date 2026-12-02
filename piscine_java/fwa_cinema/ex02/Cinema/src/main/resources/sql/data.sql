INSERT INTO users (first_name, last_name, phone, email, password_hash)
SELECT 'Ada', 'Lovelace', '+33 6 00 00 00 42', 'ada@example.com',
       '$2a$10$abcdefghijklmnopqrstuuJGpTzUgj99TY5miQ3PHoWX26EJuQomK'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'ada@example.com');

INSERT INTO login_history (user_id, authenticated_at, ip_address)
SELECT users.id, CURRENT_TIMESTAMP, '127.0.0.1'
FROM users
WHERE users.email = 'ada@example.com'
  AND NOT EXISTS (
      SELECT 1 FROM login_history WHERE login_history.user_id = users.id
  );

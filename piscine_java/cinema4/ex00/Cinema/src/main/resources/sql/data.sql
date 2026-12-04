INSERT INTO halls (name, seat_count)
SELECT 'Grand Hall', 180
WHERE NOT EXISTS (SELECT 1 FROM halls WHERE name = 'Grand Hall');

INSERT INTO halls (name, seat_count)
SELECT 'Studio 2', 72
WHERE NOT EXISTS (SELECT 1 FROM halls WHERE name = 'Studio 2');

INSERT INTO films (name, release_year, age_restriction, description, poster_filename, created_at)
SELECT 'The Last Signal', 2024, 12,
       'A small crew follows a mysterious radio transmission to the edge of the known world.',
       NULL, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM films WHERE name = 'The Last Signal' AND release_year = 2024);

INSERT INTO films (name, release_year, age_restriction, description, poster_filename, created_at)
SELECT 'A Quiet Orbit', 2025, 6,
       'Two engineers discover that the most important message is the one they have not sent.',
       NULL, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM films WHERE name = 'A Quiet Orbit' AND release_year = 2025);

INSERT INTO cinema_sessions (film_id, hall_id, starts_at, ticket_price)
SELECT f.id, h.id, TIMESTAMP '2027-01-10 19:30:00', 12.50
FROM films f CROSS JOIN halls h
WHERE f.name = 'The Last Signal' AND h.name = 'Grand Hall'
  AND NOT EXISTS (
      SELECT 1 FROM cinema_sessions s
      WHERE s.hall_id = h.id
        AND s.starts_at = TIMESTAMP '2027-01-10 19:30:00'
  );

INSERT INTO cinema_sessions (film_id, hall_id, starts_at, ticket_price)
SELECT f.id, h.id, TIMESTAMP '2027-01-11 17:00:00', 9.00
FROM films f CROSS JOIN halls h
WHERE f.name = 'A Quiet Orbit' AND h.name = 'Studio 2'
  AND NOT EXISTS (
      SELECT 1 FROM cinema_sessions s
      WHERE s.hall_id = h.id
        AND s.starts_at = TIMESTAMP '2027-01-11 17:00:00'
  );

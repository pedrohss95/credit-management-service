-- Sample partners so the API is usable immediately after start-up.
INSERT INTO partners (id, name, balance, version, created_at, updated_at)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'Acme Distribution Ltd', 50000.00, 0, now(), now()),
    ('22222222-2222-2222-2222-222222222222', 'Globex Trading',            0.00, 0, now(), now());

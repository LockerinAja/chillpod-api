WITH partner AS (SELECT id
                 FROM auth.users
                 WHERE email = 'partner@example.com'),
loc AS (INSERT
        INTO public.locations (partner_user_id, NAME, address)
        SELECT id, 'Campus Locker', 'Main Building Lobby'
        FROM partner returning id)
INSERT
INTO public.boxes (location_id, label, has_cooler)
SELECT id, 'Box 1', TRUE
FROM loc;

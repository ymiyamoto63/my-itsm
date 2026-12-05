SET LOCAL ROLE "${appDatabaseUser}";

UPDATE request_types rt
SET group_name = g.group_name
FROM (VALUES
    ('通信の障害', '困ったとき'),
    ('監視アカウントの申請', '申請')
) AS g (name, group_name)
JOIN support_desks p ON p.key = 'NET'
WHERE rt.support_desk_id = p.id AND rt.name = g.name AND rt.group_name = '';

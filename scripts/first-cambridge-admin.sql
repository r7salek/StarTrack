-- Run once as the database owner, after independently verifying the new member's
-- StarTrack account number and email. Never promote the first login automatically.
\set ON_ERROR_STOP on
BEGIN;
LOCK TABLE startrack.user_roles IN SHARE ROW EXCLUSIVE MODE;
INSERT INTO startrack.user_roles (user_id, role_id)
SELECT u.id, r.id
FROM startrack."user" u CROSS JOIN startrack.roles r
WHERE u.id = :'account'::bigint AND u.email = :'email'
  AND u.provider = 'cambridge' AND u.provider_user_id IS NOT NULL
  AND u.enabled AND NOT u."delete" AND r.name = 'ROLE_ADMIN'
  AND EXISTS (SELECT 1 FROM startrack.user_roles ur JOIN startrack.roles member ON member.id = ur.role_id
              WHERE ur.user_id = u.id AND member.name = 'ROLE_USER')
  AND NOT EXISTS (SELECT 1 FROM startrack.user_roles ur JOIN startrack."user" existing ON existing.id = ur.user_id
                  JOIN startrack.roles admin ON admin.id = ur.role_id
                  WHERE existing.provider = 'cambridge' AND admin.name = 'ROLE_ADMIN')
RETURNING user_id AS promoted_account
\gset
COMMIT;
\echo Granted administrator to StarTrack account :promoted_account

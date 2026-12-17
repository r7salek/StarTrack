-- Concurrent first logins must never create two accounts for one University identity.
CREATE UNIQUE INDEX uq_cambridge_identity ON startrack."user" (provider_user_id)
    WHERE provider = 'cambridge';

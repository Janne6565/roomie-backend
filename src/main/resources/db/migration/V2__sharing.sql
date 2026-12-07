-- Collaboration: an apartment keeps its single owner; other people get a membership row.
ALTER TABLE apartments ADD COLUMN updated_by UUID REFERENCES users (id) ON DELETE SET NULL;
UPDATE apartments SET updated_by = owner_id;

CREATE TABLE apartment_members (
    id            UUID PRIMARY KEY,
    apartment_id  UUID        NOT NULL REFERENCES apartments (id) ON DELETE CASCADE,
    user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role          VARCHAR(16) NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT apartment_members_unique UNIQUE (apartment_id, user_id)
);
CREATE INDEX apartment_members_user ON apartment_members (user_id);

-- Revoked links stay, so the invite page can say "turned off" instead of "unknown".
CREATE TABLE apartment_invites (
    id            UUID PRIMARY KEY,
    apartment_id  UUID        NOT NULL REFERENCES apartments (id) ON DELETE CASCADE,
    token         VARCHAR(32) NOT NULL,
    role          VARCHAR(16) NOT NULL,
    created_by    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at    TIMESTAMP WITH TIME ZONE,
    revoked_at    TIMESTAMP WITH TIME ZONE,
    CONSTRAINT apartment_invites_token UNIQUE (token)
);
CREATE INDEX apartment_invites_apartment ON apartment_invites (apartment_id, created_at DESC);

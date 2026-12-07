CREATE TABLE users (
    id             UUID PRIMARY KEY,
    email          VARCHAR(320) NOT NULL,
    password_hash  VARCHAR(100),
    display_name   VARCHAR(120) NOT NULL,
    token_version  INTEGER      NOT NULL DEFAULT 0,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    last_seen_at   TIMESTAMP WITH TIME ZONE
);
CREATE UNIQUE INDEX users_email_lower ON users (LOWER(email));

CREATE TABLE oauth_identities (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider   VARCHAR(32)  NOT NULL,
    subject    VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT oauth_identities_provider_subject UNIQUE (provider, subject)
);
CREATE INDEX oauth_identities_user ON oauth_identities (user_id);

CREATE TABLE apartments (
    id                  UUID PRIMARY KEY,
    owner_id            UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name                VARCHAR(120)  NOT NULL,
    icon                VARCHAR(32)   NOT NULL,
    room_height         DOUBLE PRECISION NOT NULL,
    area_square_metres  DOUBLE PRECISION NOT NULL,
    room_count          INTEGER       NOT NULL,
    document            TEXT          NOT NULL,
    revision            BIGINT        NOT NULL,
    deleted             BOOLEAN       NOT NULL DEFAULT FALSE,
    client_updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX apartments_owner ON apartments (owner_id, updated_at DESC);

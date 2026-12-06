CREATE TABLE events (
    id uuid PRIMARY KEY,
    organizer_id uuid NOT NULL REFERENCES app_users(id),
    title VARCHAR(100) NOT NULL,
    venue VARCHAR(100) NOT NULL,
    starts_at timestamptz NOT NULL,
    time_zone VARCHAR(40) NOT NULL,
    description TEXT,
    url VARCHAR(2048),
    estimated_cost NUMERIC(10,2),
    currency VARCHAR(3),
    created_at timestamptz NOT NULL DEFAULT now(),
    cancelled_at timestamptz,

    CONSTRAINT chk_event_title CHECK (btrim(title) <> ''),
    CONSTRAINT chk_event_venue CHECK (btrim(venue) <> ''),
    CONSTRAINT chk_event_time_zone CHECK (btrim(time_zone) <> ''),
    CONSTRAINT chk_event_description CHECK (btrim(description) <> '' AND char_length(description) <= 2000),
    CONSTRAINT chk_event_cost CHECK (estimated_cost >= 0 AND estimated_cost <> 'NaN'::numeric),
    CONSTRAINT chk_event_cost_currency CHECK ((estimated_cost IS NULL) = (currency IS NULL)),
    CONSTRAINT chk_event_currency CHECK (currency ~ '^[A-Z]{3}$')
);

CREATE INDEX ix_events_organizer_starts ON events (organizer_id, starts_at);

CREATE TABLE event_members (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES app_users(id),
    joined_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT uq_event_member UNIQUE (event_id, user_id)
);

CREATE INDEX ix_event_members_user_event ON event_members (user_id, event_id);

CREATE TABLE event_invitations (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,

    CONSTRAINT chk_event_invitation_token_hash CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT chk_event_invitation_expiry CHECK (expires_at > created_at),
    CONSTRAINT ex_event_invitation_period
        EXCLUDE USING gist (
            event_id WITH =,
            tstzrange(created_at, expires_at, '[)') WITH &&
        )
        WHERE (revoked_at IS NULL)
);

CREATE INDEX ix_event_invitations_event_id ON event_invitations (event_id);

CREATE TABLE trip_invitations(
    id uuid PRIMARY KEY,
    trip_id uuid NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT chk_token_expiry CHECK (expires_at > trip_invitations.created_at)
);

CREATE INDEX ix_trip_invitations_trip_id ON trip_invitations(trip_id);
CREATE TABLE ideas(
    id uuid PRIMARY KEY,
    trip_id uuid NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    author_id uuid NOT NULL REFERENCES app_users(id),
    title VARCHAR(60) NOT NULL,
    description TEXT NOT NULL,
    estimated_cost NUMERIC(10,2),
    currency VARCHAR(3),
    url VARCHAR(2048),
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT chk_idea_title CHECK (btrim(title) <> ''),
    CONSTRAINT chk_idea_description CHECK (btrim(description) <> '' AND char_length(description) <= 2000),
    CONSTRAINT chk_idea_cost CHECK (estimated_cost >= 0),
    CONSTRAINT chk_idea_cost_currency CHECK ((estimated_cost IS NULL) = (currency IS NULL)),
    CONSTRAINT chk_idea_currency CHECK (currency ~ '^[A-Z]{3}')
);

CREATE INDEX ix_ideas_trip_id ON ideas(trip_id);
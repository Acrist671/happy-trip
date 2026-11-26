CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE ideas ADD CONSTRAINT uq_ideas_id_trip UNIQUE (id, trip_id);

CREATE TABLE schedule_items(
    id uuid PRIMARY KEY,
    trip_id uuid NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    idea_id uuid NOT NULL,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,

    CONSTRAINT uq_schedule_idea UNIQUE(idea_id),
    CONSTRAINT fk_schedule_idea_trip
        FOREIGN KEY (idea_id, trip_id)
        REFERENCES ideas (id, trip_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_schedule_times CHECK (ends_at > starts_at),
    CONSTRAINT ex_schedule_no_overlap
        EXCLUDE USING gist (
        trip_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
        )
);

CREATE INDEX ix_schedule_trip_starts ON schedule_items (trip_id, starts_at);
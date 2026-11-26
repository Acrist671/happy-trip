CREATE TABLE comments(
    id uuid PRIMARY KEY,
    idea_id uuid NOT NULL REFERENCES ideas(id) ON DELETE CASCADE,
    author_id uuid NOT NULL REFERENCES app_users(id),
    text TEXT NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT chk_comment_text CHECK (
        btrim(text) <> '' AND char_length(text) <= 2000
    )
);

CREATE INDEX ix_comment_idea_created ON comments(idea_id, created_at, id);
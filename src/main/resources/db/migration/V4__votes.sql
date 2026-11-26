CREATE TABLE votes(
    id uuid PRIMARY KEY,
    idea_id uuid NOT NULL REFERENCES ideas(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES app_users(id),
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT uq_vote_idea_user UNIQUE(idea_id, user_id)
);
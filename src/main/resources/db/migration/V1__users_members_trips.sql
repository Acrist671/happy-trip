CREATE TABLE app_users(
    id UUID PRIMARY KEY,
    email VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_app_users_email ON app_users (lower(email));

CREATE TABLE trips(
    id UUID PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    city VARCHAR(70) NOT NULL,
    time_zone VARCHAR(40) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_trip_dates CHECK (end_date >= trips.start_date)
);

CREATE TABLE trip_members(
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_users(id),
    role VARCHAR(16) NOT NULL,
    joined_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT uq_trip_member UNIQUE (trip_id, user_id),
    CONSTRAINT chk_trip_role CHECK (role IN ('ORGANIZER', 'PARTICIPANT'))
);

CREATE UNIQUE INDEX ux_one_organizer_per_trip
    ON trip_members (trip_id)
    WHERE role = 'ORGANIZER';


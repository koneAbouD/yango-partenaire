-- Lot 0 — socle technique : verrous de jobs, événements Modulith, audit.

CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    lock_until TIMESTAMPTZ  NOT NULL,
    locked_at  TIMESTAMPTZ  NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);

-- Registre de publication des événements Spring Modulith (schéma 1.4).
CREATE TABLE event_publication (
    id               UUID        NOT NULL PRIMARY KEY,
    listener_id      TEXT        NOT NULL,
    event_type       TEXT        NOT NULL,
    serialized_event TEXT        NOT NULL,
    publication_date TIMESTAMPTZ NOT NULL,
    completion_date  TIMESTAMPTZ
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);

CREATE TABLE audit_log (
    id          UUID        NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur VARCHAR(100) NOT NULL,
    action      VARCHAR(100) NOT NULL,
    entite      VARCHAR(200) NOT NULL,
    avant       JSONB,
    apres       JSONB,
    date        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_entite_idx ON audit_log (entite, date DESC);

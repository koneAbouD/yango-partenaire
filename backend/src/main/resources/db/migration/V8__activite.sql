-- Lot 1 — données d'activité brutes de Yango (upsert) et agrégat journalier, source unique des calculs.

CREATE TABLE course_yango (
    order_id        VARCHAR(100) NOT NULL PRIMARY KEY,
    yango_driver_id VARCHAR(100),
    statut          VARCHAR(30)  NOT NULL,
    booked_at       TIMESTAMPTZ,
    ended_at        TIMESTAMPTZ,
    prix            BIGINT,
    mode_paiement   VARCHAR(30),
    categorie       VARCHAR(50),
    maj_le          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX course_yango_chauffeur_idx ON course_yango (yango_driver_id, ended_at);

CREATE TABLE transaction_yango (
    id              VARCHAR(200) NOT NULL PRIMARY KEY,
    yango_driver_id VARCHAR(100),
    categorie_id    VARCHAR(100),
    montant         BIGINT       NOT NULL,
    event_at        TIMESTAMPTZ  NOT NULL,
    order_id        VARCHAR(100),
    description     TEXT,
    maj_le          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX transaction_yango_chauffeur_idx ON transaction_yango (yango_driver_id, event_at);

CREATE TABLE activite_journaliere (
    chauffeur_id         UUID          NOT NULL REFERENCES chauffeur (id),
    date                 DATE          NOT NULL,
    nb_courses_terminees INTEGER       NOT NULL DEFAULT 0,
    nb_annulees          INTEGER       NOT NULL DEFAULT 0,
    heures_connexion     NUMERIC(6, 2) NOT NULL DEFAULT 0,
    revenu_brut          BIGINT        NOT NULL DEFAULT 0,
    marge_partenaire     BIGINT        NOT NULL DEFAULT 0,
    maj_le               TIMESTAMPTZ   NOT NULL DEFAULT now(),
    PRIMARY KEY (chauffeur_id, date)
);

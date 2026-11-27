-- Tentatives de connexion par numéro (POST /api/v1/auth, ADR 0015) : plafond par numéro et par adresse IP sur une
-- fenêtre glissante, contre l'énumération des numéros et l'ouverture de session en série. Les lignes plus vieilles
-- que la fenêtre sont purgées à chaque tentative.
CREATE TABLE tentative_connexion (
    id        UUID         NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    telephone VARCHAR(30),
    ip        VARCHAR(64),
    date      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX tentative_connexion_telephone_idx ON tentative_connexion (telephone, date);
CREATE INDEX tentative_connexion_ip_idx ON tentative_connexion (ip, date);
CREATE INDEX tentative_connexion_date_idx ON tentative_connexion (date);

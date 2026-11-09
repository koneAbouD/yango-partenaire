-- Lot 0 — fiche chauffeur, alimentée par la synchronisation Yango.

CREATE TABLE chauffeur (
    id                    UUID         NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    yango_driver_id       VARCHAR(100) UNIQUE,
    nom                   VARCHAR(200),
    prenom                VARCHAR(200),
    telephone             VARCHAR(30),
    permis_normalise      VARCHAR(50),
    statut                VARCHAR(20)  NOT NULL DEFAULT 'ACTIF'
        CHECK (statut IN ('ACTIF', 'BLOQUE', 'INACTIF')),
    work_status_yango     VARCHAR(20)
        CHECK (work_status_yango IN ('working', 'not_working', 'fired')),
    work_status_depuis    TIMESTAMPTZ,
    current_status_yango  VARCHAR(30),
    work_rule_id          VARCHAR(100),
    solde_yango           BIGINT,
    limite_solde_yango    BIGINT,
    niveau                VARCHAR(20)  NOT NULL DEFAULT 'BRONZE',
    plafond_personnalise  BIGINT CHECK (plafond_personnalise IS NULL OR plafond_personnalise >= 0),
    retenue_autorisee     BOOLEAN      NOT NULL DEFAULT false,
    prospecteur_id        UUID,
    parrain_id            UUID REFERENCES chauffeur (id),
    date_inscription      TIMESTAMPTZ,
    cree_yango_le         TIMESTAMPTZ,
    maj_yango_le          TIMESTAMPTZ,
    cree_le               TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX chauffeur_telephone_idx ON chauffeur (telephone);
CREATE INDEX chauffeur_permis_idx ON chauffeur (permis_normalise);
CREATE INDEX chauffeur_work_status_idx ON chauffeur (work_status_yango);

CREATE TABLE vehicule (
    id              UUID         NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    chauffeur_id    UUID         NOT NULL REFERENCES chauffeur (id),
    yango_car_id    VARCHAR(100) NOT NULL UNIQUE,
    immatriculation VARCHAR(30),
    marque          VARCHAR(100),
    modele          VARCHAR(100)
);

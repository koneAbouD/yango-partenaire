-- Lot 1 — module credit : avances, échéancier, remboursements, imputations FIFO, retenues, relances.

CREATE TABLE avance (
    id                       UUID         NOT NULL PRIMARY KEY,
    chauffeur_id             UUID         NOT NULL REFERENCES chauffeur (id),
    montant                  BIGINT       NOT NULL CHECK (montant > 0),
    statut                   VARCHAR(30)  NOT NULL CHECK (statut IN ('DEMANDEE', 'VALIDEE', 'RECHARGE_EN_COURS',
        'EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'SOLDEE', 'REFUSEE', 'ECHEC_RECHARGE', 'EN_RETARD',
        'CONTENTIEUX', 'ANNULEE')),
    niveau                   VARCHAR(20)  NOT NULL,
    date_echeance            TIMESTAMPTZ,
    demandee_par             VARCHAR(100) NOT NULL,
    demandee_le              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    premiere_validation_par  VARCHAR(100),
    valide_par               VARCHAR(100),
    valide_le                TIMESTAMPTZ,
    motif_refus              VARCHAR(500),
    operation_yango_id       UUID,
    reference_yango          VARCHAR(1000),
    motif_echec              TEXT,
    debut_le                 TIMESTAMPTZ,
    contentieux_le           TIMESTAMPTZ,
    contentieux_propose_le   TIMESTAMPTZ,
    annulation_demandee_par  VARCHAR(100),
    annulation_motif         VARCHAR(500),
    annulee_par              VARCHAR(100),
    annulee_le               TIMESTAMPTZ,
    cle_idempotence          VARCHAR(100) UNIQUE,
    maj_le                   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX avance_chauffeur_idx ON avance (chauffeur_id, demandee_le);
CREATE INDEX avance_statut_idx ON avance (statut);
CREATE UNIQUE INDEX avance_operation_yango_idx ON avance (operation_yango_id);

CREATE TABLE echeance (
    id                UUID        NOT NULL PRIMARY KEY,
    avance_id         UUID        NOT NULL REFERENCES avance (id),
    rang              INTEGER     NOT NULL CHECK (rang >= 1),
    montant           BIGINT      NOT NULL CHECK (montant > 0),
    montant_rembourse BIGINT      NOT NULL DEFAULT 0,
    date_echeance     TIMESTAMPTZ NOT NULL,
    statut            VARCHAR(30) NOT NULL CHECK (statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'SOLDEE',
        'EN_RETARD', 'ANNULEE')),
    soldee_le         TIMESTAMPTZ,
    UNIQUE (avance_id, rang),
    CONSTRAINT echeance_rembourse_borne CHECK (montant_rembourse BETWEEN 0 AND montant)
);
CREATE INDEX echeance_ouverte_idx ON echeance (date_echeance) WHERE statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD');

CREATE TABLE retenue (
    id                 UUID        NOT NULL PRIMARY KEY,
    chauffeur_id       UUID        NOT NULL REFERENCES chauffeur (id),
    montant            BIGINT      NOT NULL CHECK (montant > 0),
    solde_constate     BIGINT      NOT NULL,
    solde_bloque       BIGINT      NOT NULL,
    plancher           BIGINT      NOT NULL,
    operation_yango_id UUID        NOT NULL UNIQUE,
    statut             VARCHAR(20) NOT NULL CHECK (statut IN ('EN_COURS', 'SUCCES', 'ECHEC')),
    motif_echec        TEXT,
    cree_le            TIMESTAMPTZ NOT NULL DEFAULT now(),
    terminee_le        TIMESTAMPTZ
);
-- Une seule retenue en cours par chauffeur.
CREATE UNIQUE INDEX retenue_en_cours_unique ON retenue (chauffeur_id) WHERE statut = 'EN_COURS';

CREATE TABLE remboursement (
    id              UUID         NOT NULL PRIMARY KEY,
    chauffeur_id    UUID         NOT NULL REFERENCES chauffeur (id),
    montant         BIGINT       NOT NULL CHECK (montant > 0),
    canal           VARCHAR(20)  NOT NULL CHECK (canal IN ('ESPECES', 'WAVE', 'ORANGE', 'MTN', 'MOOV', 'RETENUE_YANGO')),
    reference       VARCHAR(200),
    encaisse_par    VARCHAR(100) NOT NULL,
    date            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    retenue_id      UUID UNIQUE REFERENCES retenue (id),
    cle_idempotence VARCHAR(100) UNIQUE
);
CREATE INDEX remboursement_chauffeur_idx ON remboursement (chauffeur_id, date DESC);

CREATE TABLE imputation (
    remboursement_id UUID   NOT NULL REFERENCES remboursement (id),
    echeance_id      UUID   NOT NULL REFERENCES echeance (id),
    montant          BIGINT NOT NULL CHECK (montant > 0),
    PRIMARY KEY (remboursement_id, echeance_id)
);

CREATE TABLE relance (
    echeance_id UUID        NOT NULL REFERENCES echeance (id),
    type        VARCHAR(10) NOT NULL CHECK (type IN ('J_MOINS_1', 'J', 'J_PLUS_3', 'J_PLUS_15', 'J_PLUS_30')),
    envoyee_le  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (echeance_id, type)
);

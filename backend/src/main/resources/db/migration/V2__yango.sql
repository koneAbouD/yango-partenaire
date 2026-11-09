-- Lot 0 — intégration Yango Fleet API : suivi des synchronisations, outbox, référentiels.

CREATE TABLE sync_etat (
    flux             VARCHAR(30) NOT NULL PRIMARY KEY,
    curseur          TEXT,
    fenetre_debut    TIMESTAMPTZ,
    fenetre_fin      TIMESTAMPTZ,
    dernier_succes   TIMESTAMPTZ,
    derniere_erreur  TEXT,
    derniere_erreur_le TIMESTAMPTZ
);

CREATE TABLE operation_yango (
    id                     UUID         NOT NULL PRIMARY KEY,
    type                   VARCHAR(30)  NOT NULL
        CHECK (type IN ('TOPUP', 'RETENUE', 'BONUS', 'REFERAL', 'CREATION_PROFIL', 'CHANGEMENT_REGLE')),
    chauffeur_id           UUID,
    yango_driver_id        VARCHAR(100),
    montant                BIGINT,
    idempotency_token      VARCHAR(64)  NOT NULL UNIQUE
        CHECK (length(idempotency_token) BETWEEN 16 AND 64),
    ref_interne            VARCHAR(100) NOT NULL,
    yango_id               VARCHAR(1000),
    version                INTEGER,
    statut                 VARCHAR(20)  NOT NULL
        CHECK (statut IN ('A_ENVOYER', 'EN_COURS', 'SUCCES', 'ECHEC', 'SAISIE_MANUELLE')),
    tentatives             INTEGER      NOT NULL DEFAULT 0,
    relances               INTEGER      NOT NULL DEFAULT 0,
    verifications          INTEGER      NOT NULL DEFAULT 0,
    prochaine_action_le    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    alerte_emise           BOOLEAN      NOT NULL DEFAULT false,
    derniere_erreur        TEXT,
    reference_manuelle     VARCHAR(200),
    payload                JSONB        NOT NULL,
    cree_le                TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cree_par               VARCHAR(100) NOT NULL,
    maj_le                 TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT operation_yango_montant_non_nul CHECK (montant IS NULL OR montant <> 0)
);
CREATE INDEX operation_yango_a_traiter_idx ON operation_yango (statut, prochaine_action_le)
    WHERE statut IN ('A_ENVOYER', 'EN_COURS');
CREATE INDEX operation_yango_chauffeur_idx ON operation_yango (chauffeur_id, cree_le DESC);

CREATE TABLE regle_travail_yango (
    id     VARCHAR(100) NOT NULL PRIMARY KEY,
    nom    VARCHAR(255) NOT NULL,
    actif  BOOLEAN      NOT NULL,
    maj_le TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE categorie_transaction_yango (
    id      VARCHAR(100) NOT NULL PRIMARY KEY,
    nom     VARCHAR(255) NOT NULL,
    groupe  VARCHAR(255),
    actif   BOOLEAN      NOT NULL DEFAULT true,
    -- Paramétré par l'administrateur, jamais écrasé par la synchronisation.
    usage   VARCHAR(20)  NOT NULL DEFAULT 'AUTRE'
        CHECK (usage IN ('COMMISSION_PARC', 'TOPUP', 'BONUS', 'AUTRE')),
    maj_le  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

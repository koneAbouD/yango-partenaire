-- Lot 3 — fidélisation : historique des niveaux, moteur de règles de promotion, récompenses, points,
-- offre de bienvenue.

CREATE TABLE historique_niveau (
    chauffeur_id   UUID        NOT NULL REFERENCES chauffeur (id),
    mois           VARCHAR(7)  NOT NULL,
    ancien_niveau  VARCHAR(20) NOT NULL REFERENCES niveau_fidelite (code),
    niveau         VARCHAR(20) NOT NULL REFERENCES niveau_fidelite (code),
    courses        INTEGER     NOT NULL,
    retard         BOOLEAN     NOT NULL,
    calcule_le     TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (chauffeur_id, mois)
);

-- Règle complète en JSON (validée par JSON Schema à l'enregistrement) ; le budget est en colonnes pour une
-- consommation atomique (scénario 8).
CREATE TABLE regle_promotion (
    id              UUID         NOT NULL PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL UNIQUE,
    libelle         VARCHAR(200) NOT NULL,
    definition      JSONB        NOT NULL,
    budget_max      BIGINT CHECK (budget_max IS NULL OR budget_max >= 0),
    budget_consomme BIGINT       NOT NULL DEFAULT 0,
    actif           BOOLEAN      NOT NULL DEFAULT true,
    cree_par        VARCHAR(100) NOT NULL,
    cree_le         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    maj_le          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT regle_budget_respecte CHECK (budget_max IS NULL OR budget_consomme <= budget_max)
);

CREATE TABLE evaluation_promotion (
    regle_id   UUID        NOT NULL REFERENCES regle_promotion (id),
    periode    VARCHAR(30) NOT NULL,
    evaluee_le TIMESTAMPTZ NOT NULL DEFAULT now(),
    attribuees INTEGER     NOT NULL DEFAULT 0,
    PRIMARY KEY (regle_id, periode)
);

CREATE TABLE recompense (
    id                 UUID         NOT NULL PRIMARY KEY,
    chauffeur_id       UUID         NOT NULL REFERENCES chauffeur (id),
    regle_id           UUID REFERENCES regle_promotion (id),
    type               VARCHAR(20)  NOT NULL CHECK (type IN ('PROMOTION', 'CASHBACK', 'PARRAINAGE', 'ECHANGE_POINTS')),
    periode            VARCHAR(60)  NOT NULL,
    periode_debut      DATE         NOT NULL,
    periode_fin        DATE         NOT NULL,
    montant            BIGINT       NOT NULL DEFAULT 0 CHECK (montant >= 0),
    points             INTEGER      NOT NULL DEFAULT 0 CHECK (points >= 0),
    cumulable          BOOLEAN      NOT NULL DEFAULT true,
    statut             VARCHAR(30)  NOT NULL CHECK (statut IN ('EN_ATTENTE', 'VALIDEE', 'VERSEMENT_EN_COURS', 'VERSEE',
        'REFUSEE', 'ECHEC')),
    filleul_id         UUID REFERENCES chauffeur (id),
    detail             VARCHAR(500),
    operation_yango_id UUID,
    valide_par         VARCHAR(100),
    motif              VARCHAR(500),
    cree_le            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    versee_le          TIMESTAMPTZ
);
CREATE INDEX recompense_chauffeur_idx ON recompense (chauffeur_id, cree_le DESC);
CREATE INDEX recompense_statut_idx ON recompense (statut);
CREATE UNIQUE INDEX recompense_operation_idx ON recompense (operation_yango_id);
CREATE UNIQUE INDEX recompense_promotion_unique ON recompense (regle_id, chauffeur_id, periode) WHERE regle_id IS NOT NULL;
CREATE UNIQUE INDEX recompense_cashback_unique ON recompense (chauffeur_id, periode) WHERE type = 'CASHBACK';
CREATE UNIQUE INDEX recompense_parrainage_unique ON recompense (filleul_id) WHERE type = 'PARRAINAGE';

CREATE TABLE mouvement_points (
    id           UUID         NOT NULL PRIMARY KEY,
    chauffeur_id UUID         NOT NULL REFERENCES chauffeur (id),
    points       INTEGER      NOT NULL CHECK (points <> 0),
    motif        VARCHAR(200) NOT NULL,
    ref          VARCHAR(150) NOT NULL UNIQUE,
    cree_le      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX mouvement_points_chauffeur_idx ON mouvement_points (chauffeur_id, cree_le DESC);

-- Offre de bienvenue (section 5.1) : règle de travail réduite pendant N jours puis retour automatique.
CREATE TABLE offre_bienvenue (
    chauffeur_id       UUID         NOT NULL PRIMARY KEY REFERENCES chauffeur (id),
    work_rule_id       VARCHAR(100) NOT NULL,
    debut              TIMESTAMPTZ  NOT NULL,
    fin                TIMESTAMPTZ  NOT NULL,
    statut             VARCHAR(20)  NOT NULL CHECK (statut IN ('ACTIVE', 'RETOUR_EN_COURS', 'TERMINEE')),
    operation_yango_id UUID
);

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('RECOMPENSE_A_VALIDER', 'BACKOFFICE', 'Récompenses à valider', '{motif}'),
    ('RECOMPENSE_VERSEE', 'PUSH', 'Prime reçue', '{montant} FCFA ont été crédités sur votre solde Yango : {motif}.'),
    ('NIVEAU_CHANGE', 'PUSH', 'Votre niveau', 'Ce mois-ci vous êtes au niveau {niveau}. {motif}'),
    ('VERSEMENT_ECHEC', 'BACKOFFICE', 'Versement non effectué', '{chauffeur} : {montant} FCFA non versés ({motif}).');

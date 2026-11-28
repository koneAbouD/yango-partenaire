-- Facteur de possession à la connexion par numéro (ADR 0017) : sur un téléphone jamais vu, la connexion attend la
-- validation d'un tiers qui connaît le demandeur — le prospecteur qui a inscrit le chauffeur, le superviseur d'un
-- prospecteur, sinon un gestionnaire.

-- Appareils déjà validés pour un numéro : la connexion y est directe.
CREATE TABLE appareil_connu (
    telephone   VARCHAR(30)  NOT NULL,
    appareil_id VARCHAR(100) NOT NULL,
    valide_le   TIMESTAMPTZ  NOT NULL,
    valide_par  VARCHAR(100) NOT NULL,
    PRIMARY KEY (telephone, appareil_id)
);

CREATE TABLE demande_connexion (
    id                       UUID         NOT NULL PRIMARY KEY,
    telephone                VARCHAR(30)  NOT NULL,
    appareil_id              VARCHAR(100) NOT NULL,
    appareil                 VARCHAR(100),
    nom_demandeur            VARCHAR(200) NOT NULL,
    role_demandeur           VARCHAR(20)  NOT NULL CHECK (role_demandeur IN ('CHAUFFEUR', 'PROSPECTEUR')),
    valideur_type            VARCHAR(20)  NOT NULL CHECK (valideur_type IN ('PROSPECTEUR', 'GESTION')),
    valideur_prospecteur_id  UUID REFERENCES prospecteur (id),
    valideur_nom             VARCHAR(200),
    -- Empreinte SHA-256 du jeton de suivi remis au seul téléphone demandeur : lui seul récupère la session.
    empreinte_jeton          VARCHAR(64)  NOT NULL,
    statut                   VARCHAR(20)  NOT NULL
        CHECK (statut IN ('EN_ATTENTE', 'ACCEPTEE', 'REFUSEE', 'EXPIREE', 'UTILISEE')),
    cree_le                  TIMESTAMPTZ  NOT NULL,
    expire_le                TIMESTAMPTZ  NOT NULL,
    decide_le                TIMESTAMPTZ,
    decide_par               VARCHAR(100),
    CHECK ((valideur_type = 'PROSPECTEUR') = (valideur_prospecteur_id IS NOT NULL))
);
CREATE INDEX demande_connexion_attente_idx ON demande_connexion (statut, valideur_type, valideur_prospecteur_id);
CREATE INDEX demande_connexion_telephone_idx ON demande_connexion (telephone, appareil_id);

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('CONNEXION_A_VALIDER', 'BACKOFFICE', 'Connexion à valider',
     '{nom} demande à se connecter sur un nouveau téléphone ({telephone}). À valider dans « Connexions ».');

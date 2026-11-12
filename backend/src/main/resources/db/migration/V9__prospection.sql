-- Lot 2 — prospection : prospecteurs, inscriptions (données chiffrées + empreintes), documents, barème versionné,
-- commissions et relevés mensuels.

CREATE TABLE prospecteur (
    id             UUID         NOT NULL PRIMARY KEY,
    nom            VARCHAR(200) NOT NULL,
    telephone      VARCHAR(30)  NOT NULL UNIQUE,
    superviseur_id UUID REFERENCES prospecteur (id),
    statut         VARCHAR(20)  NOT NULL DEFAULT 'ACTIF' CHECK (statut IN ('ACTIF', 'SUSPENDU')),
    type           VARCHAR(20)  NOT NULL DEFAULT 'INDEPENDANT' CHECK (type IN ('INDEPENDANT', 'SALARIE')),
    cree_le        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

ALTER TABLE chauffeur
    ADD CONSTRAINT chauffeur_prospecteur_fk FOREIGN KEY (prospecteur_id) REFERENCES prospecteur (id);

CREATE TABLE inscription_prospect (
    id                    UUID         NOT NULL PRIMARY KEY,
    prospecteur_id        UUID         NOT NULL REFERENCES prospecteur (id),
    statut                VARCHAR(30)  NOT NULL CHECK (statut IN ('SOUMISE', 'VALIDEE', 'CREATION_EN_COURS', 'CREEE',
        'REJETEE', 'REJETEE_DOUBLON', 'ECHEC_CREATION', 'FRAUDE')),
    prenom                VARCHAR(200) NOT NULL,
    nom                   VARCHAR(200) NOT NULL,
    -- Données personnelles chiffrées (AES-GCM) ; empreintes HMAC-SHA256 pour l'unicité (section 6.6).
    telephone_chiffre     TEXT         NOT NULL,
    permis_chiffre        TEXT         NOT NULL,
    piece_chiffree        TEXT         NOT NULL,
    empreinte_telephone   VARCHAR(64)  NOT NULL,
    empreinte_permis      VARCHAR(64)  NOT NULL,
    empreinte_piece       VARCHAR(64)  NOT NULL,
    telephone_masque      VARCHAR(30)  NOT NULL,
    permis_pays           VARCHAR(3)   NOT NULL DEFAULT 'civ',
    permis_delivre_le     DATE         NOT NULL,
    permis_expire_le      DATE         NOT NULL,
    date_naissance        DATE,
    conduit_depuis        DATE,
    latitude              NUMERIC(9, 6),
    longitude             NUMERIC(9, 6),
    appareil_id           VARCHAR(100),
    saisie_le             TIMESTAMPTZ  NOT NULL,
    soumise_le            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    signaux_fraude        JSONB        NOT NULL DEFAULT '[]',
    traitee_par           VARCHAR(100),
    traitee_le            TIMESTAMPTZ,
    motif                 VARCHAR(500),
    operation_yango_id    UUID,
    erreur_yango          TEXT,
    chauffeur_id          UUID REFERENCES chauffeur (id),
    profil_cree_le        TIMESTAMPTZ,
    CONSTRAINT inscription_permis_dates CHECK (permis_expire_le > permis_delivre_le)
);
CREATE INDEX inscription_prospecteur_idx ON inscription_prospect (prospecteur_id, soumise_le DESC);
CREATE INDEX inscription_statut_idx ON inscription_prospect (statut);
CREATE UNIQUE INDEX inscription_operation_idx ON inscription_prospect (operation_yango_id);
-- Une personne ne peut avoir qu'un dossier vivant (les dossiers rejetés n'empêchent pas une nouvelle tentative).
CREATE UNIQUE INDEX inscription_telephone_unique ON inscription_prospect (empreinte_telephone)
    WHERE statut NOT IN ('REJETEE', 'REJETEE_DOUBLON');
CREATE UNIQUE INDEX inscription_permis_unique ON inscription_prospect (empreinte_permis)
    WHERE statut NOT IN ('REJETEE', 'REJETEE_DOUBLON');
CREATE UNIQUE INDEX inscription_piece_unique ON inscription_prospect (empreinte_piece)
    WHERE statut NOT IN ('REJETEE', 'REJETEE_DOUBLON');
CREATE INDEX inscription_appareil_idx ON inscription_prospect (appareil_id);

CREATE TABLE document_inscription (
    id             UUID         NOT NULL PRIMARY KEY,
    inscription_id UUID         NOT NULL REFERENCES inscription_prospect (id),
    type           VARCHAR(30)  NOT NULL CHECK (type IN ('PERMIS', 'PIECE_IDENTITE', 'PHOTO_CHAUFFEUR', 'VEHICULE')),
    cle_stockage   VARCHAR(300) NOT NULL,
    content_type   VARCHAR(100) NOT NULL,
    taille         INTEGER      NOT NULL,
    latitude       NUMERIC(9, 6),
    longitude      NUMERIC(9, 6),
    pris_le        TIMESTAMPTZ  NOT NULL,
    cree_le        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (inscription_id, type)
);

CREATE TABLE bareme_prospection (
    version                   INTEGER      NOT NULL PRIMARY KEY,
    actif_depuis              TIMESTAMPTZ  NOT NULL,
    prime_activation          BIGINT       NOT NULL,
    seuil_activation_courses  INTEGER      NOT NULL,
    delai_activation_jours    INTEGER      NOT NULL,
    prime_retention           BIGINT       NOT NULL,
    seuil_retention_courses   INTEGER      NOT NULL,
    delai_retention_jours     INTEGER      NOT NULL,
    taux_recurrent            NUMERIC(5, 4) NOT NULL,
    mois_recurrents           INTEGER      NOT NULL,
    paliers                   JSONB        NOT NULL,
    coefficients_qualite      JSONB        NOT NULL,
    delai_reactivation_jours  INTEGER      NOT NULL
);

-- Barème de la section 6.3 / 6.4 (exemples à calibrer) : modifiable en ajoutant une version.
INSERT INTO bareme_prospection VALUES (1, '2026-01-01T00:00:00Z', 2000, 10, 14, 3000, 60, 30, 0.1000, 3,
    '[{"min": 1, "max": 10, "majoration": 0.0}, {"min": 11, "max": 25, "majoration": 0.2}, {"min": 26, "max": null, "majoration": 0.4}]',
    '[{"retardMax": 0.10, "inclusif": false, "coefficient": 1.0}, {"retardMax": 0.20, "inclusif": true, "coefficient": 0.8}, {"retardMax": null, "inclusif": true, "coefficient": 0.5}]',
    90);

CREATE TABLE releve_prospecteur (
    id             UUID         NOT NULL PRIMARY KEY,
    prospecteur_id UUID         NOT NULL REFERENCES prospecteur (id),
    mois           VARCHAR(7)   NOT NULL,
    total          BIGINT       NOT NULL,
    statut         VARCHAR(20)  NOT NULL CHECK (statut IN ('CALCULE', 'VALIDE', 'PAYE')),
    valide_par     VARCHAR(100),
    valide_le      TIMESTAMPTZ,
    canal_paiement VARCHAR(20),
    reference      VARCHAR(200),
    paye_le        TIMESTAMPTZ,
    calcule_le     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (prospecteur_id, mois)
);

CREATE TABLE commission_prospecteur (
    id                UUID         NOT NULL PRIMARY KEY,
    prospecteur_id    UUID         NOT NULL REFERENCES prospecteur (id),
    chauffeur_id      UUID REFERENCES chauffeur (id),
    releve_id         UUID         NOT NULL REFERENCES releve_prospecteur (id),
    type              VARCHAR(20)  NOT NULL CHECK (type IN ('ACTIVATION', 'RETENTION', 'RECURRENTE', 'BONUS_PALIER', 'REPRISE')),
    montant           BIGINT       NOT NULL,
    mois              VARCHAR(7)   NOT NULL,
    mois_reference    VARCHAR(7),
    bareme_version    INTEGER      NOT NULL REFERENCES bareme_prospection (version),
    commission_reprise_id UUID REFERENCES commission_prospecteur (id),
    detail            VARCHAR(500)
);
CREATE INDEX commission_prospecteur_idx ON commission_prospecteur (prospecteur_id, mois);
-- Une prime d'activation ou de rétention par chauffeur, une commission récurrente par mois et par chauffeur,
-- une reprise par commission reprise.
CREATE UNIQUE INDEX commission_prime_unique ON commission_prospecteur (chauffeur_id, type)
    WHERE type IN ('ACTIVATION', 'RETENTION');
CREATE UNIQUE INDEX commission_recurrente_unique ON commission_prospecteur (chauffeur_id, mois_reference)
    WHERE type = 'RECURRENTE';
CREATE UNIQUE INDEX commission_reprise_unique ON commission_prospecteur (commission_reprise_id)
    WHERE type = 'REPRISE';

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('INSCRIPTION_A_VALIDER', 'BACKOFFICE', 'Inscription à valider', '{prospecteur} a inscrit {chauffeur}.{signaux}'),
    ('INSCRIPTION_SUSPECTE', 'BACKOFFICE', 'Inscription suspecte', '{prospecteur} : {motif}'),
    ('CREATION_PROFIL_ECHEC', 'BACKOFFICE', 'Profil Yango non créé', '{chauffeur} : {motif}'),
    ('ACTIVATION_FAIBLE', 'BACKOFFICE', 'Taux d''activation faible', '{prospecteur} : {motif}'),
    ('RELEVE_DISPONIBLE', 'PUSH', 'Relevé disponible', 'Votre relevé de {mois} est disponible : {montant} FCFA.');

-- Changement de numéro d'un chauffeur (ADR 0037) : demandé dans l'application ou créé par la gestion, vérifié par
-- appels téléphoniques, appliqué chez Yango puis ici. Ni SMS ni WhatsApp.
CREATE TABLE changement_numero (
    id                UUID         NOT NULL PRIMARY KEY,
    chauffeur_id      UUID         NOT NULL REFERENCES chauffeur (id) ON DELETE CASCADE,
    ancien_telephone  VARCHAR(30)  NOT NULL,
    nouveau_telephone VARCHAR(30)  NOT NULL,
    origine           VARCHAR(20)  NOT NULL CHECK (origine IN ('APPLICATION', 'GESTION')),
    -- Téléphone (appareil) du chauffeur, qui reste autorisé sous le nouveau numéro ; vide si créé par la gestion.
    appareil_id       VARCHAR(100),
    demande_par       VARCHAR(100) NOT NULL,
    statut            VARCHAR(20)  NOT NULL
        CHECK (statut IN ('EN_ATTENTE', 'EN_COURS', 'ACCEPTEE', 'REFUSEE', 'ANNULEE', 'EXPIREE')),
    cree_le           TIMESTAMPTZ  NOT NULL,
    expire_le         TIMESTAMPTZ  NOT NULL,
    -- Numéros dictés qui ne correspondaient pas.
    essais            INTEGER      NOT NULL DEFAULT 0 CHECK (essais >= 0),
    ancien_numero     VARCHAR(20) CHECK (ancien_numero IN ('CONFIRME', 'INJOIGNABLE')),
    motif             VARCHAR(500),
    traite_le         TIMESTAMPTZ,
    traite_par        VARCHAR(100),
    CHECK (ancien_telephone <> nouveau_telephone)
);
-- Une seule demande ouverte par chauffeur, et par nouveau numéro.
CREATE UNIQUE INDEX changement_numero_chauffeur_ouvert_idx ON changement_numero (chauffeur_id)
    WHERE statut IN ('EN_ATTENTE', 'EN_COURS');
CREATE UNIQUE INDEX changement_numero_nouveau_ouvert_idx ON changement_numero (nouveau_telephone)
    WHERE statut IN ('EN_ATTENTE', 'EN_COURS');
CREATE INDEX changement_numero_chauffeur_idx ON changement_numero (chauffeur_id, cree_le DESC);

-- Dernier changement de titulaire d'un numéro : les jetons émis avant ne valent plus rien. Le compte Keycloak ne connaît
-- que le numéro ; réattribué à un autre chauffeur, il lui ouvrirait la session de l'ancien.
CREATE TABLE numero_ferme (
    telephone VARCHAR(30) NOT NULL PRIMARY KEY,
    ferme_le  TIMESTAMPTZ NOT NULL
);

ALTER TABLE session_appareil DROP CONSTRAINT session_appareil_motif_revocation_check;
ALTER TABLE session_appareil ADD CONSTRAINT session_appareil_motif_revocation_check
    CHECK (motif_revocation IN ('NOUVELLE_CONNEXION', 'DECONNEXION', 'GESTION', 'REUTILISATION', 'AUTRE_APPAREIL',
                                'EXPIREE', 'COMPTE_INACTIF', 'NUMERO_CHANGE'));

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('NUMERO_A_VALIDER', 'BACKOFFICE', 'Changement de numéro à valider',
     'Changement de numéro demandé pour {nom}. À vérifier par téléphone dans « Numéros ».'),
    ('NUMERO_DEMANDE', 'PUSH', 'Changement de numéro demandé',
     'Un changement de numéro a été demandé sur votre compte ({heure}). Si ce n''est pas vous, annulez-le dans l''application et appelez votre gestionnaire.'),
    ('NUMERO_CHANGE', 'PUSH', 'Numéro changé',
     'Le numéro de votre compte a été changé ({heure}). Connectez-vous avec votre nouveau numéro. Si ce n''est pas vous, appelez votre gestionnaire.'),
    ('NUMERO_REFUSE', 'PUSH', 'Changement de numéro refusé',
     'Votre changement de numéro a été refusé : {motif}');

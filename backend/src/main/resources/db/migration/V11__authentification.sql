-- Authentification par le backend (ADR 0013) : codes OTP des chauffeurs et prospecteurs, et lien entre un
-- numéro de téléphone et son compte Keycloak.

CREATE TABLE code_otp (
    id          UUID         NOT NULL PRIMARY KEY,
    telephone   VARCHAR(30)  NOT NULL,
    -- Empreinte BCrypt du code : le code lui-même n'est jamais stocké.
    empreinte   VARCHAR(100) NOT NULL,
    expire_le   TIMESTAMPTZ  NOT NULL,
    tentatives  INTEGER      NOT NULL DEFAULT 0 CHECK (tentatives >= 0),
    consomme    BOOLEAN      NOT NULL DEFAULT false,
    cree_le     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX code_otp_telephone_idx ON code_otp (telephone, cree_le DESC);

-- Un compte Keycloak par numéro, partagé si la personne est à la fois chauffeur et prospecteur.
CREATE TABLE compte_mobile (
    telephone        VARCHAR(30)  NOT NULL PRIMARY KEY,
    keycloak_user_id VARCHAR(100) NOT NULL UNIQUE,
    cree_le          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

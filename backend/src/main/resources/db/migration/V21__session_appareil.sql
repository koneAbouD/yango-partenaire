-- Session d'appareil (ADR 0029) : après la connexion par numéro, le téléphone reçoit un jeton longue durée, rangé
-- dans le coffre chiffré par le code d'accès. Il rouvre la session au déverrouillage, indépendamment des délais de
-- session du realm Keycloak (partagé avec VTC Manager). Seules les empreintes SHA-256 des jetons sont conservées.
--
-- Rotation en deux temps, tolérante aux réponses perdues : chaque réouverture remet un jeton « proposé » ; le
-- jeton « courant » reste valable tant que le proposé n'a pas servi. Quand il sert, il devient courant et l'ancien
-- courant est « retiré » : le présenter de nouveau trahit une copie du jeton, et la session est révoquée.
CREATE TABLE session_appareil (
    id                 UUID         NOT NULL PRIMARY KEY,
    telephone          VARCHAR(30)  NOT NULL,
    appareil_id        VARCHAR(100) NOT NULL,
    appareil           VARCHAR(100),
    empreinte_courante VARCHAR(64)  NOT NULL UNIQUE,
    empreinte_proposee VARCHAR(64) UNIQUE,
    empreinte_retiree  VARCHAR(64) UNIQUE,
    cree_le            TIMESTAMPTZ  NOT NULL,
    utilisee_le        TIMESTAMPTZ  NOT NULL,
    -- Fenêtre glissante : repoussée à chaque réouverture.
    expire_le          TIMESTAMPTZ  NOT NULL,
    revoquee_le        TIMESTAMPTZ,
    motif_revocation   VARCHAR(30)
        CHECK (motif_revocation IN ('NOUVELLE_CONNEXION', 'DECONNEXION', 'GESTION', 'REUTILISATION',
                                    'AUTRE_APPAREIL', 'EXPIREE', 'COMPTE_INACTIF')),
    revoquee_par       VARCHAR(100),
    CHECK ((revoquee_le IS NULL) = (motif_revocation IS NULL))
);
CREATE INDEX session_appareil_telephone_idx ON session_appareil (telephone, cree_le DESC);

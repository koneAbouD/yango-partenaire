-- Un seul téléphone par compte mobile (ADR 0042) : la connexion sur un autre téléphone ferme l'ancien, qui ne se
-- reconnecte qu'après validation par le back-office.

-- Jetons Keycloak émis avant cette date refusés : sans cela, l'ancien téléphone garderait la main jusqu'à leur fin.
CREATE TABLE telephone_remplace (
    telephone    VARCHAR(30) NOT NULL PRIMARY KEY,
    jetons_depuis TIMESTAMPTZ NOT NULL
);

ALTER TABLE demande_connexion DROP CONSTRAINT demande_connexion_motif_check;
ALTER TABLE demande_connexion ADD CONSTRAINT demande_connexion_motif_check
    CHECK (motif IN ('NOUVEAU_TELEPHONE', 'CODE_OUBLIE', 'ANCIEN_TELEPHONE'));

-- Anciens téléphones restés autorisés alors qu'un autre a la session ouverte : à faire valider aussi.
DELETE FROM appareil_connu a
WHERE EXISTS (SELECT 1 FROM session_appareil s WHERE s.telephone = a.telephone AND s.revoquee_le IS NULL
                                                 AND s.expire_le > now() AND s.appareil_id <> a.appareil_id);

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('ANCIEN_TELEPHONE_A_VALIDER', 'BACKOFFICE', 'Retour sur un ancien téléphone',
     '{nom} ({telephone}) demande à se reconnecter sur un téléphone remplacé depuis par un autre. À valider dans « Connexions ».');

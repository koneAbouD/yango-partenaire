-- Code d'accès oublié (ADR 0041) : la connexion qui permet d'en choisir un nouveau est validée par un administrateur,
-- même sur un téléphone déjà connu.
ALTER TABLE demande_connexion ADD COLUMN motif VARCHAR(20) NOT NULL DEFAULT 'NOUVEAU_TELEPHONE'
    CHECK (motif IN ('NOUVEAU_TELEPHONE', 'CODE_OUBLIE'));

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('CODE_OUBLIE_A_VALIDER', 'BACKOFFICE', 'Code oublié à valider',
     '{nom} a oublié son code d''accès ({telephone}) et demande à en choisir un nouveau. À valider dans « Connexions ».');

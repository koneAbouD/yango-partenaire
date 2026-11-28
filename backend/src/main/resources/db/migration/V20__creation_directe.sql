-- Autonomie des prospecteurs (ADR 0025) : création sans validation des chauffeurs, ajout direct de véhicules ;
-- sinon, les nouveaux véhicules passent par une demande validée par la gestion.
ALTER TABLE prospecteur ADD COLUMN creation_directe BOOLEAN NOT NULL DEFAULT false;

CREATE TABLE demande_vehicule (
    id                       UUID         NOT NULL PRIMARY KEY,
    prospecteur_id           UUID         NOT NULL REFERENCES prospecteur (id),
    inscription_id           UUID         NOT NULL REFERENCES inscription_prospect (id),
    chauffeur_id             UUID         NOT NULL REFERENCES chauffeur (id),
    marque                   VARCHAR(60)  NOT NULL,
    modele                   VARCHAR(60)  NOT NULL,
    annee                    INTEGER      NOT NULL,
    couleur                  VARCHAR(20)  NOT NULL,
    immatriculation          VARCHAR(20)  NOT NULL,
    boite                    VARCHAR(20)  NOT NULL,
    statut                   VARCHAR(20)  NOT NULL CHECK (statut IN ('EN_ATTENTE', 'ACCEPTEE', 'REFUSEE')),
    cree_le                  TIMESTAMPTZ  NOT NULL,
    decide_par               VARCHAR(100),
    decide_le                TIMESTAMPTZ,
    motif                    TEXT,
    yango_car_id             VARCHAR(100)
);
CREATE INDEX demande_vehicule_attente_idx ON demande_vehicule (statut, cree_le);
CREATE UNIQUE INDEX demande_vehicule_plaque_attente ON demande_vehicule (immatriculation) WHERE statut = 'EN_ATTENTE';

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('VEHICULE_A_VALIDER', 'BACKOFFICE', 'Véhicule à valider',
     '{prospecteur} demande l''ajout du véhicule {immatriculation} ({libelle}) pour {chauffeur}. À valider dans « Véhicules ».');

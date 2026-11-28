-- Véhicules du parc Yango (cars/list), synchronisés au démarrage du backend puis chaque nuit (ADR 0021). La table
-- `vehicule` reste celle du véhicule lié à chaque chauffeur.
CREATE TABLE vehicule_parc (
    yango_car_id             VARCHAR(100) NOT NULL PRIMARY KEY,
    immatriculation          VARCHAR(30),
    immatriculation_normalisee VARCHAR(30),
    marque                   VARCHAR(60),
    modele                   VARCHAR(60),
    annee                    INTEGER,
    couleur                  VARCHAR(30),
    statut                   VARCHAR(30),
    vu_le                    TIMESTAMPTZ  NOT NULL,
    maj_le                   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX vehicule_parc_plaque_idx ON vehicule_parc (immatriculation_normalisee);

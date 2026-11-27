-- Historique des véhicules du chauffeur (ADR 0016) : changements faits depuis l'application et changements faits
-- chez Yango (Control room), détectés par la synchronisation. Un instantané de la plaque et du modèle est conservé :
-- l'historique reste lisible même si le véhicule disparaît du parc.
CREATE TABLE changement_vehicule (
    id                       UUID         NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    chauffeur_id             UUID         NOT NULL REFERENCES chauffeur (id),
    ancien_yango_car_id      VARCHAR(100),
    ancienne_immatriculation VARCHAR(30),
    ancienne_marque          VARCHAR(100),
    ancien_modele            VARCHAR(100),
    nouveau_yango_car_id     VARCHAR(100),
    nouvelle_immatriculation VARCHAR(30),
    nouvelle_marque          VARCHAR(100),
    nouveau_modele           VARCHAR(100),
    origine                  VARCHAR(20)  NOT NULL CHECK (origine IN ('APPLICATION', 'YANGO')),
    date                     TIMESTAMPTZ  NOT NULL
);
CREATE INDEX changement_vehicule_chauffeur_idx ON changement_vehicule (chauffeur_id, date DESC);

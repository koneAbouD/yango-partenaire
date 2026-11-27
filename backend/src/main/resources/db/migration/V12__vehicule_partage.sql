-- Un véhicule du parc peut être partagé entre plusieurs chauffeurs (ADR 0016) : l'unicité porte désormais sur le
-- couple (chauffeur, véhicule), plus sur le véhicule seul. Sans cela, la synchronisation de deux chauffeurs liés au
-- même véhicule le faisait passer de l'un à l'autre à chaque profil lu.
ALTER TABLE vehicule DROP CONSTRAINT IF EXISTS vehicule_yango_car_id_key;
ALTER TABLE vehicule ADD CONSTRAINT vehicule_chauffeur_vehicule_uk UNIQUE (chauffeur_id, yango_car_id);
CREATE INDEX vehicule_yango_car_id_idx ON vehicule (yango_car_id);

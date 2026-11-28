-- Inscription (ADR 0019) : le permis sert de pièce d'identité, le numéro d'une autre pièce devient facultatif ;
-- le dossier peut porter un véhicule, créé dans le parc Yango puis lié au chauffeur après la création de son profil.

ALTER TABLE inscription_prospect ALTER COLUMN piece_chiffree DROP NOT NULL;
ALTER TABLE inscription_prospect ALTER COLUMN empreinte_piece DROP NOT NULL;

ALTER TABLE inscription_prospect
    ADD COLUMN vehicule_marque          VARCHAR(60),
    ADD COLUMN vehicule_modele          VARCHAR(60),
    ADD COLUMN vehicule_annee           INTEGER,
    ADD COLUMN vehicule_couleur         VARCHAR(20)
        CHECK (vehicule_couleur IN ('BLANC', 'NOIR', 'GRIS', 'BEIGE', 'JAUNE', 'ORANGE', 'ROUGE', 'ROSE', 'VIOLET',
                                    'BLEU', 'BLEU_CLAIR', 'VERT', 'MARRON')),
    ADD COLUMN vehicule_immatriculation VARCHAR(20),
    ADD COLUMN vehicule_boite           VARCHAR(20) CHECK (vehicule_boite IN ('MANUELLE', 'AUTOMATIQUE')),
    ADD COLUMN vehicule_operation_id    UUID REFERENCES operation_yango (id),
    ADD COLUMN vehicule_yango_car_id    VARCHAR(100),
    ADD COLUMN vehicule_erreur          TEXT,
    ADD CONSTRAINT inscription_vehicule_complet CHECK (
        (vehicule_immatriculation IS NULL) = (vehicule_marque IS NULL)
        AND (vehicule_immatriculation IS NULL) = (vehicule_modele IS NULL)
        AND (vehicule_immatriculation IS NULL) = (vehicule_annee IS NULL)
        AND (vehicule_immatriculation IS NULL) = (vehicule_couleur IS NULL)
        AND (vehicule_immatriculation IS NULL) = (vehicule_boite IS NULL));

ALTER TABLE operation_yango DROP CONSTRAINT operation_yango_type_check;
ALTER TABLE operation_yango ADD CONSTRAINT operation_yango_type_check
    CHECK (type IN ('TOPUP', 'RETENUE', 'BONUS', 'REFERAL', 'CREATION_PROFIL', 'CHANGEMENT_REGLE',
                    'CREATION_VEHICULE'));

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('VEHICULE_INSCRIPTION_ECHEC', 'BACKOFFICE', 'Véhicule non ajouté',
     'Le véhicule {immatriculation} de {chauffeur} n''a pas pu être ajouté au parc Yango : {motif}. Le profil du chauffeur est créé ; ajoutez le véhicule dans le Control room.');

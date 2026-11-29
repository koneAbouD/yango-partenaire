-- Affectation d'un véhicule depuis le back-office (ADR 0030) : le changement est tracé avec l'origine GESTION et
-- le chauffeur est prévenu par un message qui nomme la gestion plutôt que « si ce n'est pas vous ».
ALTER TABLE changement_vehicule DROP CONSTRAINT changement_vehicule_origine_check;
ALTER TABLE changement_vehicule ADD CONSTRAINT changement_vehicule_origine_check
    CHECK (origine IN ('APPLICATION', 'GESTION', 'YANGO'));

INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('VEHICULE_AFFECTE', 'PUSH', 'Véhicule affecté',
     'Votre gestionnaire a lié votre compte au véhicule {immatriculation} ({heure}).');

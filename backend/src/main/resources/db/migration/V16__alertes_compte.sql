-- Alertes de sécurité du compte (ADR 0018) : le chauffeur est prévenu de chaque ouverture de session et de chaque
-- changement de véhicule ; le chauffeur qui partageait un véhicule pris est prévenu, à défaut la gestion.
-- Les textes push s'affichent sur l'écran verrouillé : ni montant ni nom complet.
INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('CONNEXION_NOUVELLE', 'PUSH', 'Nouvelle connexion à votre compte',
     'Votre compte Partenaire vient d''être ouvert ({appareil}, {heure}). Si ce n''est pas vous, appelez votre gestionnaire.'),
    ('VEHICULE_CHANGE', 'PUSH', 'Changement de véhicule',
     'Votre compte est désormais lié au véhicule {immatriculation} ({heure}). Si ce n''est pas vous, appelez votre gestionnaire.'),
    ('VEHICULE_RETIRE', 'PUSH', 'Véhicule retiré',
     'Votre compte n''est plus lié au véhicule {immatriculation} ({heure}). Si ce n''est pas attendu, appelez votre gestionnaire.'),
    ('VEHICULE_PRIS', 'PUSH', 'Votre véhicule a été pris',
     '{prenom} a pris le véhicule {immatriculation} que vous partagez ({heure}). Si ce n''est pas convenu, prévenez votre gestionnaire.'),
    ('VEHICULE_PRIS_EN_SERVICE', 'BACKOFFICE', 'Véhicule en service pris',
     '{nom} ({telephone}) a pris le véhicule {immatriculation}, en service chez Yango ({statut}) sans autre chauffeur connu. À vérifier.');

-- Chauffeur ajouté depuis le back-office (ADR 0023) : dossier sans prospecteur, saisi et validé par la gestion.
ALTER TABLE inscription_prospect ALTER COLUMN prospecteur_id DROP NOT NULL;
ALTER TABLE inscription_prospect ADD COLUMN saisi_par VARCHAR(100);
ALTER TABLE inscription_prospect ADD CONSTRAINT inscription_auteur
    CHECK (prospecteur_id IS NOT NULL OR saisi_par IS NOT NULL);

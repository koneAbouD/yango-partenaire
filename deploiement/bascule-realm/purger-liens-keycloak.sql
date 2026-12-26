-- Oublie les liens numéro → compte Keycloak (table compte_mobile), à chaque changement de realm (ADR 0040), dans un
-- sens comme dans l'autre. Les identifiants enregistrés désignent des comptes de l'ancien realm. Le backend recrée
-- chaque lien à la connexion suivante : il cherche le compte par son nom d'utilisateur (225XXXXXXXXXX), sinon le crée.
--
-- Rien d'autre n'est touché : chauffeurs, avances, téléphones autorisés et sessions d'appareil restent en place.
-- À lancer backend ARRÊTÉ (refusé sinon : il recréerait des liens vers l'ancien realm). Rejouable.
--
--   docker exec -i timescaledb psql -U partenaire -d partenaire < purger-liens-keycloak.sql
\set ON_ERROR_STOP on

BEGIN;
SET LOCAL lock_timeout = '10s';

DO $$
DECLARE
    autres integer;
BEGIN
    SELECT count(*) INTO autres FROM pg_stat_activity
     WHERE datname = current_database() AND backend_type = 'client backend' AND pid <> pg_backend_pid();
    IF autres > 0 THEN
        RAISE EXCEPTION 'Purge refusée : % autre(s) connexion(s) à la base. Arrêter le backend, puis relancer.', autres;
    END IF;
END $$;

LOCK TABLE compte_mobile IN ACCESS EXCLUSIVE MODE;
SELECT count(*) AS liens_a_supprimer FROM compte_mobile;
DELETE FROM compte_mobile;

COMMIT;

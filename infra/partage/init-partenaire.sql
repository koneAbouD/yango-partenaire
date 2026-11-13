-- Base et rôle de Partenaire dans le PostgreSQL de l'infrastructure partagée (ADR 0014), à côté de vtc_manager.
-- Rejouable. À lancer par un administrateur de ce PostgreSQL, avec le mot de passe DB_PASSWORD de infra/.env :
--   docker exec -i postgres psql -U <administrateur> -d postgres -v mdp="'<DB_PASSWORD>'" < infra/partage/init-partenaire.sql
SELECT format('CREATE ROLE partenaire LOGIN PASSWORD %L', :mdp)
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'partenaire') \gexec
ALTER ROLE partenaire WITH LOGIN PASSWORD :mdp;

SELECT 'CREATE DATABASE partenaire OWNER partenaire ENCODING ''UTF8'' TEMPLATE template0'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'partenaire') \gexec

-- Aucun accès des autres applications à cette base, ni de Partenaire aux leurs.
REVOKE ALL ON DATABASE partenaire FROM PUBLIC;
GRANT ALL ON DATABASE partenaire TO partenaire;

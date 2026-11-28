-- Base et rôle de Partenaire dans le PostgreSQL commun du VPS (conteneur timescaledb), à côté de vtc_manager.
-- Rejouable. À lancer par l'administrateur de ce PostgreSQL (POSTGRES_USER de /opt/.env), avec le DB_PASSWORD
-- du .env de Partenaire :
--   docker exec -i timescaledb psql -U <POSTGRES_USER> -d postgres -v mdp="'<DB_PASSWORD>'" < init-partenaire.sql
SELECT format('CREATE ROLE partenaire LOGIN PASSWORD %L', :mdp)
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'partenaire') \gexec
ALTER ROLE partenaire WITH LOGIN PASSWORD :mdp;

SELECT 'CREATE DATABASE partenaire OWNER partenaire ENCODING ''UTF8'' TEMPLATE template0'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'partenaire') \gexec

-- Aucun accès des autres applications à cette base, ni de Partenaire aux leurs.
REVOKE ALL ON DATABASE partenaire FROM PUBLIC;
GRANT ALL ON DATABASE partenaire TO partenaire;

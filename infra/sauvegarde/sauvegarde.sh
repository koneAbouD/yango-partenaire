#!/bin/sh
# Sauvegarde quotidienne chiffrée des bases (section 7) : pg_dump → gzip → GPG symétrique AES256.
# Planifier sur le VPS : 0 3 * * * cd /opt/partenaire/infra && docker compose --profile sauvegarde run --rm sauvegarde
# Restauration : gpg -d fichier.sql.gz.gpg | gunzip | psql -d <base>   (à tester chaque mois)
set -eu
apk add --no-cache gnupg >/dev/null
horodatage=$(date -u +%Y%m%dT%H%M%SZ)
# La base de Keycloak appartient à l'infrastructure de VTC Manager, sauvegardée avec elle.
for base in partenaire; do
    fichier="/sauvegardes/${base}-${horodatage}.sql.gz.gpg"
    pg_dump --no-owner --dbname="$base" | gzip -9 \
        | gpg --batch --yes --symmetric --cipher-algo AES256 --passphrase "$BACKUP_GPG_PASSPHRASE" -o "$fichier"
    echo "Sauvegarde écrite : $fichier"
done
find /sauvegardes -name '*.gpg' -mtime +"${RETENTION_JOURS:-30}" -delete

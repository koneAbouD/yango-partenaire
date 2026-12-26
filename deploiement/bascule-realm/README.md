# Bascule vers un realm propre à Partenaire (ADR 0040)

Fait passer Partenaire du realm `vtc-manager`, partagé avec VTC Manager, au realm `partenaire` du même Keycloak.
À faire une fois, sur le VPS. Une nouvelle installation n'en a pas besoin : `../README.md` crée directement le realm.

| | |
| --- | --- |
| Coupure de Partenaire | étape B seulement : arrêt et redémarrage du backend |
| VTC Manager | ni coupure, ni changement |
| Chauffeurs et prospecteurs | ressaisissent leur code d'accès ; leur téléphone reste autorisé, leur compte est recréé seul |
| Gestion | se reconnecte, avec un **nouveau mot de passe** (l'ancien ne se copie pas) |
| Application mobile | aucune mise à jour |

## A. Préparer (sans coupure, la veille par exemple)

Depuis le poste, à la racine du dépôt :

```bash
scp -r deploiement/keycloak deploiement/bascule-realm root@<vps>:/opt/tmk-partenaire/
```

1. **Créer le realm**, sur le VPS. Les secrets des clients sont ceux du `.env` ; script rejouable.

   ```bash
   cd /opt/tmk-partenaire && set -a && . ./.env && set +a
   read -p "Admin Keycloak : " KC_ADMIN && read -s -p "Mot de passe : " KC_ADMIN_PASSWORD && echo && export KC_ADMIN KC_ADMIN_PASSWORD
   docker run --rm -v /opt/tmk-partenaire/keycloak:/k:ro --network opt_infra_net \
     -e REALM=partenaire -e KC_URL=http://keycloak:8080/keycloak -e SSL_REQUIS=none \
     -e KC_ADMIN -e KC_ADMIN_PASSWORD -e KEYCLOAK_CLIENT_SECRET -e KEYCLOAK_ADMIN_CLIENT_SECRET \
     alpine:3.20 sh /k/creer-realm.sh
   ```

   `SSL_REQUIS=none`, comme `vtc-manager` : Nginx termine le HTTPS et ce Keycloak ne le sait pas. Avec `external`,
   il répond « HTTPS required » à toute adresse publique, liens de réinitialisation du mot de passe compris.

   La sortie doit contenir « Échange de jetons autorisé ». Un « AVERTISSEMENT : options token-exchange… » veut dire
   que chauffeurs et prospecteurs ne pourraient pas se connecter : **ne pas basculer**, voir `../README.md`, étape 1.
   Ne pas tenir compte de la dernière ligne du script (« Pour l'utiliser… ») : le `.env` se change à l'étape B.

2. **Relever l'adresse exacte de l'émetteur**, à reporter dans `KEYCLOAK_ISSUER_URI` :

   ```bash
   curl -s https://auth.tmk.camdvr.org/keycloak/realms/partenaire/.well-known/openid-configuration | grep -o '"issuer":"[^"]*"'
   ```

   Il commence comme celui de `vtc-manager` (même Keycloak), quelle que soit l'adresse appelée.

3. **Serveur de courriel** (« mot de passe oublié » de la gestion) : console Keycloak, realm `partenaire`,
   *Realm settings* → *Email*, mêmes valeurs que dans `vtc-manager` (le mot de passe SMTP n'y est pas lisible), puis
   *Test connection*. Si `vtc-manager` n'en a pas, rien à faire.

4. **Recréer les comptes de gestion.** Liste actuelle : realm `vtc-manager` → *Clients* → `partenaire-backend` →
   *Roles* → `ADMIN`, `GESTIONNAIRE`, `SUPERVISEUR` → *Users in role*. Pour chacun, dans le realm `partenaire` :
   - *Users* → *Add user* : **même identifiant** (l'historique de Partenaire le cite), courriel, *Email verified*,
     prénom et nom, tous obligatoires, sans action requise ;
   - *Credentials* : mot de passe, 10 caractères au moins, **Temporary : Off** (un mot de passe temporaire bloque
     la connexion) ;
   - *Role mapping* → *Assign role* → *Filter by clients* : rôle du client `partenaire-backend`.

   Ne pas recréer les chauffeurs ni les prospecteurs.

   Sans la console (elle peut renvoyer sur l'adresse HTTP de Keycloak, non chiffrée), sur le VPS :

   ```bash
   kc() { docker exec -it keycloak /opt/keycloak/bin/kcadm.sh "$@"; }
   kc config credentials --server http://localhost:8080/keycloak --realm master --user <admin Keycloak>
   kc create users -r partenaire -s username=<identifiant> -s email=<courriel> -s firstName=<prénom> -s lastName=<nom> \
     -s enabled=true -s emailVerified=true
   kc set-password -r partenaire --username <identifiant>      # demandé une seule fois, sans confirmation
   kc add-roles -r partenaire --uusername <identifiant> --cclientid partenaire-backend --rolename <RÔLE>
   docker exec keycloak rm -f /opt/keycloak/.keycloak/kcadm.config      # à la fin : oublie la session
   ```

5. **Vérifier un compte `ADMIN`** avant de couper quoi que ce soit (`200` attendu) :

   ```bash
   read -p "Identifiant : " U && read -s -p "Mot de passe : " P && echo
   curl -s -o /dev/null -w '%{http_code}\n' -d grant_type=password -d client_id=partenaire-backend \
     --data-urlencode "client_secret=$KEYCLOAK_CLIENT_SECRET" --data-urlencode "username=$U" --data-urlencode "password=$P" \
     https://auth.tmk.camdvr.org/keycloak/realms/partenaire/protocol/openid-connect/token
   unset U P KC_ADMIN KC_ADMIN_PASSWORD
   ```

## B. Basculer (coupure)

Hors des heures d'activité, et hors des jobs de nuit (de 1 h à 6 h). L'ordre compte : la purge se fait backend arrêté.

```bash
cd /opt/tmk-partenaire

# 1. Sauvegardes
docker exec timescaledb pg_dump -U partenaire -Fc partenaire > sauvegardes/avant-bascule-realm.dump
cp -p .env .env.avant-bascule

# 2. Configuration
grep -q '^KEYCLOAK_REALM=' .env || echo 'KEYCLOAK_REALM=partenaire' >> .env
sed -i -e 's#^KEYCLOAK_REALM=.*#KEYCLOAK_REALM=partenaire#' \
  -e '/^KEYCLOAK_\(ISSUER_URI\|JWK_SET_URI\)=/s#/realms/vtc-manager#/realms/partenaire#' .env
grep -E '^KEYCLOAK_(REALM|ISSUER_URI|JWK_SET_URI)=' .env
```

Les trois lignes doivent désigner `partenaire`, et `KEYCLOAK_ISSUER_URI` être **exactement** l'émetteur relevé en A.2.

```bash
# 3. Arrêt, purge, redémarrage
docker compose -f docker-compose-prod.yaml --env-file .env stop partenaire-backend
docker exec -i timescaledb psql -U partenaire -d partenaire < bascule-realm/purger-liens-keycloak.sql
docker compose -f docker-compose-prod.yaml --env-file .env up -d --force-recreate partenaire-backend
```

La purge affiche le nombre de liens et se termine par `COMMIT`. « Purge refusée » : une connexion à la base reste
ouverte (backend, `psql`, sauvegarde) ; la fermer et relancer **avant** de redémarrer le backend.

## C. Vérifier

1. `curl -s https://partenaire.tmk.camdvr.org/actuator/health` → `{"status":"UP"}`.
2. Back-office : connexion d'un administrateur, ouverture d'une fiche chauffeur.
3. Application, téléphone déjà connecté : saisir le code d'accès → l'accueil s'ouvre, sans nouvelle validation.
4. Application, connexion par numéro d'un chauffeur et d'un prospecteur.
5. Leurs comptes `225…` apparaissent dans *Users* du realm `partenaire`.
6. `docker logs partenaire-backend 2>&1 | grep '"level":"ERROR"'` → rien de nouveau.

| Symptôme | Cause |
| --- | --- |
| Connexion acceptée, puis 401 partout | `KEYCLOAK_ISSUER_URI` différent de l'émetteur (A.2) |
| Chauffeurs refusés, gestion acceptée | purge oubliée, ou échange de jetons non autorisé (A.1) |
| « Service de connexion indisponible » | realm ou client absent, ou secret différent : relancer A.1 |

## D. Revenir en arrière

Possible tant que l'étape E n'est pas faite. Les liens sont purgés aussi dans ce sens : ils désignent alors le nouveau
realm. Aucune restauration de la base n'est nécessaire.

```bash
cd /opt/tmk-partenaire
docker compose -f docker-compose-prod.yaml --env-file .env stop partenaire-backend
cp -p .env.avant-bascule .env
docker exec -i timescaledb psql -U partenaire -d partenaire < bascule-realm/purger-liens-keycloak.sql
docker compose -f docker-compose-prod.yaml --env-file .env up -d --force-recreate partenaire-backend
```

## E. Nettoyer (après une ou deux semaines sans incident)

Dans le realm `vtc-manager`, supprimer les clients `partenaire-backend` et `partenaire-admin` : ce dernier peut encore
gérer les comptes de VTC Manager. **Ne supprimer aucun utilisateur** : les chauffeurs s'en servent pour VTC Manager.
Sur le VPS, supprimer `.env.avant-bascule` (il contient les secrets). Ce nettoyage interdit l'étape D.

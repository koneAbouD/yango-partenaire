# ADR 0040 — Realm Keycloak propre à Partenaire

- Statut : accepté — 26 décembre 2026 ; bascule de la production à faire (`deploiement/bascule-realm/README.md`).
  Remplace, dans l'ADR 0013, le partage du realm de VTC Manager. Le reste de l'ADR 0013 est inchangé.

## Contexte
Les comptes mobiles étaient partagés avec VTC Manager, dans le realm `vtc-manager`. Quand le numéro d'un chauffeur est
modifié dans VTC Manager, celui-ci demande à Keycloak de renommer le compte. Si le realm l'accepte :
- la connexion à Partenaire avec l'ancien numéro ouvre un jeton au nouveau numéro : « Aucun chauffeur du parc ne
  correspond à ce compte » ;
- si le numéro change aussi chez Yango, le compte est déjà lié à l'ancien numéro (`compte_mobile.keycloak_user_id`
  unique) et la connexion avec le nouveau échoue.

Depuis l'ADR 0037, Partenaire refuse les jetons de VTC Manager et les mots de passe des comptes mobiles : partager les
comptes n'apporte plus rien aux chauffeurs.

## Décisions
- Realm `partenaire`, dans le même Keycloak, créé par `deploiement/keycloak/creer-realm.sh`. Le renommage d'un compte y
  est interdit (`editUsernameAllowed: false`), y compris à un administrateur.
- Mot de passe : 10 caractères au moins, différent de l'identifiant (règle du realm, annoncée par le backend).
- Le format des comptes mobiles ne change pas (`225XXXXXXXXXX`).
- `compte_mobile` est vidée à la bascule, backend arrêté, par un script et non par Flyway : la purge doit coïncider avec
  le changement de configuration, pas avec une livraison. Les liens se recréent à la connexion suivante.
- En développement, le défaut reste `vtc-manager` ; `KEYCLOAK_REALM=partenaire` choisit le realm propre.

## Conséquences
- Un numéro modifié dans VTC Manager n'a plus aucun effet dans Partenaire, qui garde celui de Yango. Il se change par
  la demande de l'ADR 0037 ou au Control room.
- Téléphones autorisés et sessions d'appareil sont en base (ADR 0017, 0029) : ils survivent à la bascule.
- Une personne de la gestion qui utilise les deux applications a deux comptes et deux mots de passe.
- Le serveur de courriel se règle aussi dans ce realm.

-- Lot 1 — file d'envoi des notifications (push, SMS, WhatsApp) et alertes du back-office.

CREATE TABLE gabarit_message (
    code    VARCHAR(50)  NOT NULL,
    canal   VARCHAR(20)  NOT NULL CHECK (canal IN ('PUSH', 'SMS', 'WHATSAPP', 'BACKOFFICE')),
    titre   VARCHAR(200) NOT NULL,
    texte   TEXT         NOT NULL,
    maj_le  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (code, canal)
);

-- Variables : {montant}, {date}, {retenue}, {jours}, {chauffeur}, {motif}, {lien}
INSERT INTO gabarit_message (code, canal, titre, texte) VALUES
    ('RELANCE_J_MOINS_1', 'PUSH', 'Échéance demain', 'Rappel : {montant} FCFA à rembourser avant le {date}.{retenue}'),
    ('RELANCE_J_MOINS_1', 'SMS', 'Échéance demain', 'Rappel : {montant} FCFA à rembourser avant le {date}.{retenue}'),
    ('RELANCE_J', 'PUSH', 'Échéance aujourd''hui', 'Votre échéance de {montant} FCFA arrive aujourd''hui ({date}). Payez par mobile money : {lien}'),
    ('RELANCE_J', 'WHATSAPP', 'Échéance aujourd''hui', 'Votre échéance de {montant} FCFA arrive aujourd''hui ({date}). Payez par mobile money : {lien}'),
    ('RELANCE_J_PLUS_3', 'SMS', 'Retard', 'Votre échéance de {montant} FCFA est en retard de {jours} jours. Les nouvelles avances sont bloquées.'),
    ('RELANCE_J_PLUS_3', 'BACKOFFICE', 'Retard de remboursement', '{chauffeur} : {montant} FCFA en retard de {jours} jours.'),
    ('CONTENTIEUX_PROPOSE', 'BACKOFFICE', 'Contentieux proposé', '{chauffeur} : {montant} FCFA en retard de {jours} jours. Passage en contentieux proposé.'),
    ('CONTENTIEUX_AUTOMATIQUE', 'BACKOFFICE', 'Contentieux', '{chauffeur} : dette passée en contentieux ({motif}).'),
    ('RETENUE_EFFECTUEE', 'PUSH', 'Retenue effectuée', '{montant} FCFA ont été retenus sur votre solde Yango pour rembourser votre avance.'),
    ('RECHARGE_EFFECTUEE', 'PUSH', 'Recharge effectuée', 'Votre solde Yango a été rechargé de {montant} FCFA. À rembourser avant le {date}.'),
    ('RECHARGE_REFUSEE', 'PUSH', 'Recharge refusée', 'Votre demande de recharge de {montant} FCFA a été refusée. {motif}'),
    ('RECHARGE_ECHEC', 'BACKOFFICE', 'Recharge en échec', 'La recharge de {montant} FCFA pour {chauffeur} a échoué : {motif}'),
    ('AVANCE_A_VALIDER', 'BACKOFFICE', 'Avance à valider', '{chauffeur} demande une recharge de {montant} FCFA.'),
    ('ALERTE_YANGO', 'BACKOFFICE', 'Intégration Yango', '{motif}'),
    ('ECART_SOLDE', 'BACKOFFICE', 'Écart comptable', '{motif}'),
    ('AVOIR_CHAUFFEUR', 'BACKOFFICE', 'Avoir chauffeur', '{motif}'),
    ('RETENUE_ECHEC', 'BACKOFFICE', 'Retenue non aboutie', '{chauffeur} : retenue de {montant} FCFA refusée par Yango ({motif}).');

CREATE TABLE notification (
    id                   UUID         NOT NULL PRIMARY KEY,
    destinataire_type    VARCHAR(20)  NOT NULL CHECK (destinataire_type IN ('CHAUFFEUR', 'ROLE')),
    destinataire_id      VARCHAR(100) NOT NULL,
    telephone            VARCHAR(30),
    canal                VARCHAR(20)  NOT NULL CHECK (canal IN ('PUSH', 'SMS', 'WHATSAPP', 'BACKOFFICE')),
    gabarit              VARCHAR(50)  NOT NULL,
    titre                VARCHAR(200) NOT NULL,
    contenu              TEXT         NOT NULL,
    reference            VARCHAR(200),
    statut               VARCHAR(20)  NOT NULL CHECK (statut IN ('A_ENVOYER', 'ENVOYEE', 'ECHEC', 'LUE')),
    tentatives           INTEGER      NOT NULL DEFAULT 0,
    prochaine_tentative_le TIMESTAMPTZ NOT NULL DEFAULT now(),
    derniere_erreur      TEXT,
    cree_le              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    envoyee_le           TIMESTAMPTZ,
    lue_le               TIMESTAMPTZ,
    lue_par              VARCHAR(100)
);
CREATE INDEX notification_a_envoyer_idx ON notification (prochaine_tentative_le) WHERE statut = 'A_ENVOYER';
CREATE INDEX notification_destinataire_idx ON notification (destinataire_type, destinataire_id, cree_le DESC);

CREATE TABLE appareil (
    jeton_push    VARCHAR(500) NOT NULL PRIMARY KEY,
    chauffeur_id  UUID         NOT NULL,
    plateforme    VARCHAR(20)  NOT NULL,
    maj_le        TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX appareil_chauffeur_idx ON appareil (chauffeur_id);

CREATE TABLE consentement (
    utilisateur_id VARCHAR(100) NOT NULL,
    type           VARCHAR(30)  NOT NULL CHECK (type IN ('PROMO_SMS', 'PROMO_WHATSAPP', 'PROMO_PUSH')),
    valeur         BOOLEAN      NOT NULL,
    date           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (utilisateur_id, type)
);

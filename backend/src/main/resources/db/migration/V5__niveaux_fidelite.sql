-- Lot 1 — paramètres des niveaux de fidélité utilisés par le crédit (plafond, délai, validation, échéancier).
-- Le recalcul mensuel des niveaux arrive au lot 3 ; les valeurs sont modifiables depuis le back-office.

CREATE TABLE niveau_fidelite (
    code                  VARCHAR(20)   NOT NULL PRIMARY KEY,
    ordre                 INTEGER       NOT NULL UNIQUE,
    libelle               VARCHAR(50)   NOT NULL,
    seuil_courses         INTEGER       NOT NULL CHECK (seuil_courses >= 0),
    plafond_credit        BIGINT        NOT NULL CHECK (plafond_credit >= 0),
    delai_heures          INTEGER       NOT NULL CHECK (delai_heures > 0),
    nombre_versements     INTEGER       NOT NULL DEFAULT 1 CHECK (nombre_versements BETWEEN 1 AND 6),
    validation_auto       BOOLEAN       NOT NULL DEFAULT false,
    multiplicateur_points NUMERIC(4, 2) NOT NULL DEFAULT 1,
    work_rule_id          VARCHAR(100),
    maj_le                TIMESTAMPTZ   NOT NULL DEFAULT now()
);

INSERT INTO niveau_fidelite (code, ordre, libelle, seuil_courses, plafond_credit, delai_heures, nombre_versements,
                             validation_auto, multiplicateur_points) VALUES
    ('BRONZE',  1, 'Bronze',    0, 10000,  48, 1, false, 1.0),
    ('ARGENT',  2, 'Argent',   80, 20000,  72, 1, true,  1.2),
    ('OR',      3, 'Or',      150, 35000, 120, 2, true,  1.5),
    ('PLATINE', 4, 'Platine', 250, 50000, 168, 1, true,  2.0);

ALTER TABLE chauffeur
    ADD CONSTRAINT chauffeur_niveau_fk FOREIGN KEY (niveau) REFERENCES niveau_fidelite (code);

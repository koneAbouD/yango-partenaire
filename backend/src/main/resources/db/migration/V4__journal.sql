-- Lot 0 — journal comptable immuable en partie double et projection solde_chauffeur.

CREATE TABLE piece_comptable (
    id             UUID         NOT NULL PRIMARY KEY,
    type_operation VARCHAR(50)  NOT NULL,
    ref_operation  VARCHAR(100) NOT NULL,
    libelle        VARCHAR(500),
    cree_le        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cree_par       VARCHAR(100) NOT NULL,
    -- Une opération métier ne peut être comptabilisée qu'une fois.
    CONSTRAINT piece_comptable_operation_unique UNIQUE (type_operation, ref_operation)
);

CREATE TABLE ecriture_journal (
    id             BIGSERIAL    NOT NULL PRIMARY KEY,
    piece_id       UUID         NOT NULL REFERENCES piece_comptable (id),
    compte         VARCHAR(80)  NOT NULL,
    sens           CHAR(1)      NOT NULL CHECK (sens IN ('D', 'C')),
    montant        BIGINT       NOT NULL CHECK (montant > 0),
    type_operation VARCHAR(50)  NOT NULL,
    ref_operation  VARCHAR(100) NOT NULL,
    cree_le        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cree_par       VARCHAR(100) NOT NULL
);
CREATE INDEX ecriture_journal_compte_idx ON ecriture_journal (compte);
CREATE INDEX ecriture_journal_piece_idx ON ecriture_journal (piece_id);

-- Insertion seule : toute modification ou suppression est refusée.
CREATE FUNCTION journal_interdire_modification() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Le journal comptable est immuable : % interdit sur %', TG_OP, TG_TABLE_NAME
        USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER ecriture_journal_immuable
    BEFORE UPDATE OR DELETE ON ecriture_journal
    FOR EACH ROW EXECUTE FUNCTION journal_interdire_modification();
CREATE TRIGGER ecriture_journal_immuable_truncate
    BEFORE TRUNCATE ON ecriture_journal
    FOR EACH STATEMENT EXECUTE FUNCTION journal_interdire_modification();
CREATE TRIGGER piece_comptable_immuable
    BEFORE UPDATE OR DELETE ON piece_comptable
    FOR EACH ROW EXECUTE FUNCTION journal_interdire_modification();
CREATE TRIGGER piece_comptable_immuable_truncate
    BEFORE TRUNCATE ON piece_comptable
    FOR EACH STATEMENT EXECUTE FUNCTION journal_interdire_modification();

-- Projection mise à jour dans la même transaction SQL que les écritures (compte 411-<chauffeur>).
-- en_attente est alimenté par le module credit (lot 1).
CREATE TABLE solde_chauffeur (
    chauffeur_id UUID        NOT NULL PRIMARY KEY,
    encours      BIGINT      NOT NULL DEFAULT 0,
    en_attente   BIGINT      NOT NULL DEFAULT 0 CHECK (en_attente >= 0),
    maj_le       TIMESTAMPTZ NOT NULL DEFAULT now()
);
